package org.example.agents;

import jade.core.Agent;
import jade.core.behaviours.CyclicBehaviour;
import jade.domain.DFService;
import jade.domain.FIPAAgentManagement.DFAgentDescription;
import jade.domain.FIPAAgentManagement.ServiceDescription;
import jade.domain.FIPAException;
import jade.lang.acl.ACLMessage;
import jade.lang.acl.MessageTemplate;
import org.example.model.TransportOption;
import org.example.model.TravelRequest;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Serializable;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

public class TransportAgent extends Agent {
    private String assignedMode; // "TRAIN" or "AIR"
    private List<TransportOption> dataset = new ArrayList<>();

    @Override
    protected void setup() {
        Object[] args = getArguments();
        if (args != null && args.length > 0) {
            assignedMode = args[0].toString().toUpperCase();
        } else {
            assignedMode = "ANY";
        }

        // 1. Load dataset from resources
        loadTransportDataset("/data/europe_travel_transport.csv");

        // 2. Register service in JADE Directory Facilitator (DF)
        registerInDF();

        System.out.println("[" + getLocalName() + "] Ready. Mode: " + assignedMode + " | Loaded options: " + dataset.size());

        // 3. Listen for incoming search requests
        addBehaviour(new HandleSearchRequestBehaviour());
    }

    private void loadTransportDataset(String resourcePath) {
        InputStream is = getClass().getResourceAsStream(resourcePath);
        if (is == null) {
            System.err.println("[" + getLocalName() + "] Resource not found: " + resourcePath);
            return;
        }

        try (BufferedReader reader = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
            reader.readLine(); // Skip header row
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.trim().isEmpty()) continue;
                String[] columns = line.split(",");
                TransportOption option = new TransportOption(columns);
                if (assignedMode.equals("ANY") || option.getMode().equals(assignedMode)) {
                    dataset.add(option);
                }
            }
        } catch (Exception e) {
            System.err.println("[" + getLocalName() + "] Failed to load CSV: " + e.getMessage());
        }
    }

    private void registerInDF() {
        DFAgentDescription dfd = new DFAgentDescription();
        dfd.setName(getAID());
        ServiceDescription sd = new ServiceDescription();
        sd.setType("transport-service");
        sd.setName("transport-" + assignedMode.toLowerCase());
        dfd.addServices(sd);
        try {
            DFService.register(this, dfd);
        } catch (FIPAException fe) {
            fe.printStackTrace();
        }
    }

    public List<TransportOption> searchOptions(TravelRequest req) {
        return dataset.stream()
                .filter(opt -> opt.getOriginCity().equalsIgnoreCase(req.getOrigin()))
                .filter(opt -> opt.getDestinationCity().equalsIgnoreCase(req.getDestination()))
                .filter(opt -> req.getPreferredMode().equals("ANY") || opt.getMode().equalsIgnoreCase(req.getPreferredMode()))
                .filter(opt -> opt.getPriceEur() <= req.getMaxTransportEur())
                .filter(opt -> opt.getDurationMin() <= req.getMaxTransportDurationMin())
                .collect(Collectors.toList());
    }

    private class HandleSearchRequestBehaviour extends CyclicBehaviour {
        @Override
        public void action() {
            MessageTemplate mt = MessageTemplate.MatchPerformative(ACLMessage.REQUEST);
            ACLMessage msg = myAgent.receive(mt);

            if (msg != null) {
                try {
                    TravelRequest req = (TravelRequest) msg.getContentObject();
                    System.out.println("[" + getLocalName() + "] Received search request " + req.getRequestId()
                            + ": " + req.getOrigin() + " -> " + req.getDestination());

                    List<TransportOption> matches = searchOptions(req);
                    ACLMessage reply = msg.createReply();

                    if (!matches.isEmpty()) {
                        reply.setPerformative(ACLMessage.INFORM);
                        reply.setContentObject((Serializable) matches);
                        System.out.println("[" + getLocalName() + "] Found " + matches.size() + " matching option(s). Sending INFORM.");
                    } else {
                        reply.setPerformative(ACLMessage.REFUSE);
                        reply.setContent("No matching " + assignedMode + " options found.");
                        System.out.println("[" + getLocalName() + "] No matches found. Sending REFUSE.");
                    }
                    send(reply);
                } catch (Exception e) {
                    e.printStackTrace();
                    ACLMessage failure = msg.createReply();
                    failure.setPerformative(ACLMessage.FAILURE);
                    failure.setContent("Could not process the transport search.");
                    send(failure);
                }
            } else {
                block();
            }
        }
    }

    @Override
    protected void takeDown() {
        try {
            DFService.deregister(this);
        } catch (FIPAException ignored) {}
        System.out.println("[" + getLocalName() + "] Terminating.");
    }
}