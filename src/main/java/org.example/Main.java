package org.example;

import jade.core.AID;
import jade.core.Agent;
import jade.core.Profile;
import jade.core.ProfileImpl;
import jade.core.Runtime;
import jade.core.behaviours.CyclicBehaviour;
import jade.core.behaviours.WakerBehaviour;
import jade.domain.DFService;
import jade.domain.FIPAAgentManagement.DFAgentDescription;
import jade.domain.FIPAAgentManagement.ServiceDescription;
import jade.domain.FIPAException;
import jade.lang.acl.ACLMessage;
import jade.lang.acl.MessageTemplate;
import jade.wrapper.AgentContainer;
import jade.wrapper.AgentController;
import org.example.model.TravelRequest;
import org.example.agents.PlannerAgent;
import org.example.agents.UserAgent;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Entry point for running a local test harness of the transport subsystem inside JADE.
 * Starts the main container, spawns two TransportAgent instances (TRAIN and AIR),
 * and runs a temporary nested test agent that feeds requests from a CSV file.
 */
public class Main {

    public static void main(String[] args) {
        try {
            // Obtain the singleton JADE runtime and configure a Main Container with the RMA GUI enabled
            Runtime runtime = Runtime.instance();
            Profile profile = new ProfileImpl();
            profile.setParameter(Profile.GUI, "true");

            AgentContainer mainContainer = runtime.createMainContainer(profile);
            System.out.println("JADE main container started: " + mainContainer.getName());

            // Create a TransportAgent dedicated to TRAIN options (passed via agent startup arguments)
            AgentController trainAgent = mainContainer.createNewAgent(
                    "trainAgent",
                    "org.example.agents.TransportAgent",
                    new Object[]{"TRAIN"}
            );

            AgentController plannerAgent = mainContainer.createNewAgent(
                    "plannerAgent",
                    PlannerAgent.class.getName(), null);

            AgentController userAgent = mainContainer.createNewAgent(
                    "userAgent",
                    UserAgent.class.getName(), null);

            // Create a second TransportAgent dedicated to AIR options
            AgentController airAgent = mainContainer.createNewAgent(
                    "airAgent",
                    "org.example.agents.TransportAgent",
                    new Object[]{"AIR"}
            );

            AgentController westHotelsAgent = mainContainer.createNewAgent(
                    "westHotelsAgent",
                    "org.example.agents.AccommodationAgent",
                    new Object[]{"WEST"}
            );

            AgentController eastHotelsAgent = mainContainer.createNewAgent(
                    "eastHotelsAgent",
                    "org.example.agents.AccommodationAgent",
                    new Object[]{"EAST"}
            );

            // Create the test agent (static nested class so it doesn't pollute production packages)
            // Argument specifies how many CSV rows to read and send during this test run
            AgentController csvTester = mainContainer.createNewAgent(
                    "csvTester",
                    "org.example.Main$CsvTesterAgent",
                    new Object[]{5} // Change to 500 to test the full dataset
            );

            // Start all agents asynchronously on the JADE platform
            trainAgent.start();
            airAgent.start();
            westHotelsAgent.start();
            eastHotelsAgent.start();

            plannerAgent.start();
            userAgent.start();

            csvTester.start();

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    /**
     * Temporary test-only agent that mimics a planner by reading TravelRequest rows
     * from a CSV file, discovering transport providers via the Directory Facilitator (DF),
     * and logging INFORM / REFUSE replies.
     */
    public static class CsvTesterAgent extends Agent {
        // Classpath location resolved from src/main/resources/data/europe_travel_user_requests_500.csv
        private static final String REQUESTS_CSV = "/data/europe_travel_user_requests_500.csv";
        private int maxRows = 5;

        @Override
        protected void setup() {
            // Read optional row-limit argument passed when creating this agent
            Object[] args = getArguments();
            if (args != null && args.length > 0) {
                maxRows = Integer.parseInt(args[0].toString());
            }

            // Delay test execution by 2000 ms so TransportAgents have time to start
            // and register their services in the Directory Facilitator before we search
            addBehaviour(new WakerBehaviour(this, 2000) {
                @Override
                protected void onWake() {
                    runTest();
                }
            });
        }

        private void runTest() {
            try {
                DFAgentDescription[] transportProviders = findProviders("transport-service");
                DFAgentDescription[] accommodationProviders = findProviders("accommodation-service");
                System.out.println("[CsvTester] Found " + transportProviders.length + " transport provider(s) and "
                        + accommodationProviders.length + " accommodation provider(s).");

                List<DFAgentDescription> providers = new ArrayList<>();
                providers.addAll(Arrays.asList(transportProviders));
                providers.addAll(Arrays.asList(accommodationProviders));
                if (providers.isEmpty()) {
                    return;
                }

                // Load up to maxRows travel requests from the CSV resource
                List<TravelRequest> requests = loadRequests(maxRows);
                System.out.println("[CsvTester] Loaded " + requests.size() + " request(s) from " + REQUESTS_CSV);
                if (requests.isEmpty()) {
                    return;
                }

                // Each request is sent to every discovered transport provider
                int expectedReplies = requests.size() * providers.size();

                for (TravelRequest req : requests) {
                    for (DFAgentDescription provider : providers) {
                        AID aid = provider.getName();

                        // Create an ACL REQUEST message carrying a serialized TravelRequest object
                        ACLMessage msg = new ACLMessage(ACLMessage.REQUEST);
                        msg.addReceiver(aid);
                        // Tag the conversation ID so replies can be traced back to request + agent
                        msg.setConversationId(req.getRequestId() + ":" + aid.getLocalName());
                        msg.setContentObject(req);
                        send(msg);
                    }
                }

                // Attach a cyclic behaviour to continuously receive and log provider responses
                addBehaviour(new CyclicBehaviour(this) {
                    private int receivedCount = 0;

                    @Override
                    public void action() {
                        // Match only INFORM (matching options found) or REFUSE (no matching options)
                        MessageTemplate mt = MessageTemplate.or(
                                MessageTemplate.MatchPerformative(ACLMessage.INFORM),
                                MessageTemplate.MatchPerformative(ACLMessage.REFUSE)
                        );
                        ACLMessage reply = myAgent.receive(mt);

                        if (reply != null) {
                            receivedCount++;
                            String from = reply.getSender().getLocalName();
                            String conv = reply.getConversationId();

                            if (reply.getPerformative() == ACLMessage.INFORM) {
                                try {
                                    List<?> results = (List<?>) reply.getContentObject();
                                    System.out.println("[CsvTester] [" + conv + "] INFORM from " + from
                                            + " -> " + results.size() + " option(s)");
                                    for (Object opt : results) {
                                        System.out.println("    " + opt);
                                    }
                                } catch (Exception e) {
                                    e.printStackTrace();
                                }
                            } else {
                                // Provider had no options satisfying the request constraints
                                System.out.println("[CsvTester] [" + conv + "] REFUSE from " + from
                                        + " -> " + reply.getContent());
                            }

                            // Print completion summary once all expected responses have arrived
                            if (receivedCount >= expectedReplies) {
                                System.out.println("[CsvTester] Completed (" + receivedCount + "/" + expectedReplies + " replies).");
                            }
                        } else {
                            // Suspend this behaviour until a new matching ACL message arrives
                            block();
                        }
                    }
                });
            } catch (Exception e) {
                e.printStackTrace();
            }
        }

        private DFAgentDescription[] findProviders(String serviceType) throws FIPAException {
            DFAgentDescription template = new DFAgentDescription();
            ServiceDescription sd = new ServiceDescription();
            sd.setType(serviceType);
            template.addServices(sd);
            return DFService.search(this, template);
        }

        /**
         * Reads up to {@code limit} data rows from the user requests CSV on the classpath
         * and converts each row into a {@link TravelRequest}.
         */
        private List<TravelRequest> loadRequests(int limit) {
            List<TravelRequest> list = new ArrayList<>();
            InputStream is = getClass().getResourceAsStream(REQUESTS_CSV);
            if (is == null) {
                System.err.println("[CsvTester] Could not find resource: " + REQUESTS_CSV);
                return list;
            }

            try (BufferedReader reader = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
                // Read and log the CSV column header line so column positions can be verified easily
                String header = reader.readLine();
                System.out.println("[CsvTester] Header: " + header);

                String line;
                int lineNo = 1;
                while ((line = reader.readLine()) != null && list.size() < limit) {
                    lineNo++;
                    if (line.trim().isEmpty()) {
                        continue; // Skip blank lines
                    }

                    // split(",", -1) preserves trailing empty columns instead of dropping them
                    String[] c = line.split(",", -1);
                    String neg = c[10].trim().toLowerCase();
                    boolean negotiationEnabled = neg.equals("true") || neg.equals("yes") || neg.equals("1");

                    TravelRequest req = new TravelRequest(
                            c[0].trim(),                        // requestId
                            c[1].trim(),                        // origin
                            c[2].trim(),                        // destination
                            Double.parseDouble(c[3].trim()),    // maxTransportEur
                            Double.parseDouble(c[4].trim()),    // maxHotelPerNightEur
                            Integer.parseInt(c[5].trim()),      // nights
                            c[6].trim(),                        // preferredMode
                            Integer.parseInt(c[7].trim()),      // maxTransportDurationMin
                            Double.parseDouble(c[8].trim()),    // minHotelRating
                            Double.parseDouble(c[9].trim()),    // maxCenterDistanceKm
                            negotiationEnabled
                    );
                    list.add(req);
                }
            } catch (Exception e) {
                System.err.println("[CsvTester] Error reading requests CSV: " + e.getMessage());
                e.printStackTrace();
            }
            return list;
        }
    }
}