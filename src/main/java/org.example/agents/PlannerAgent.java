
package org.example.agents;

import jade.core.Agent;
import jade.core.AID;
import jade.core.behaviours.CyclicBehaviour;
import jade.lang.acl.ACLMessage;
import jade.domain.DFService;
import jade.domain.FIPAException;
import jade.domain.FIPAAgentManagement.DFAgentDescription;
import jade.domain.FIPAAgentManagement.ServiceDescription;

import org.example.model.TravelRequest;
import org.example.model.TransportOption;
import org.example.model.AccommodationOption;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class PlannerAgent extends Agent {

    private final Map<String, PendingRequest> pendingRequests =
            new HashMap<>();

    private final Map<String, String> conversationToRequest =
            new HashMap<>();

    @Override
    protected void setup() {
        System.out.println("PlannerAgent started: " + getLocalName());

        registerService();

        addBehaviour(new CyclicBehaviour(this) {
            @Override
            public void action() {
                ACLMessage message = receive();

                if (message != null) {
                    if (message.getPerformative() == ACLMessage.REQUEST) {
                        handleUserRequest(message);

                    } else if (message.getPerformative() == ACLMessage.INFORM
                            || message.getPerformative() == ACLMessage.REFUSE
                            || message.getPerformative() == ACLMessage.FAILURE) {
                        handleProviderReply(message);
                    }
                } else {
                    block();
                }
            }
        });
    }

    private void registerService() {
        DFAgentDescription agentDescription = new DFAgentDescription();
        agentDescription.setName(getAID());

        ServiceDescription serviceDescription = new ServiceDescription();
        serviceDescription.setType("planner-service");
        serviceDescription.setName("travel-planner");

        agentDescription.addServices(serviceDescription);

        try {
            DFService.register(this, agentDescription);
            System.out.println("PlannerAgent registered in DF.");
        } catch (FIPAException e) {
            e.printStackTrace();
        }
    }

    // Receives a travel request and discovers all providers
    private void handleUserRequest(ACLMessage message) {
        try {
            TravelRequest request =
                    (TravelRequest) message.getContentObject();

            System.out.println("\n[PlannerAgent] Received request "
                    + request.getRequestId() + ": "
                    + request.getOrigin() + " -> "
                    + request.getDestination());

            DFAgentDescription[] transportProviders =
                    findProviders("transport-service");

            DFAgentDescription[] accommodationProviders =
                    findProviders("accommodation-service");

            List<DFAgentDescription> allProviders =
                    new ArrayList<>();

            for (DFAgentDescription provider : transportProviders) {
                allProviders.add(provider);
            }

            for (DFAgentDescription provider : accommodationProviders) {
                allProviders.add(provider);
            }

            if (allProviders.isEmpty()) {
                sendUserReply(message,
                        "No transport or accommodation providers were found.");
                return;
            }

            PendingRequest pending = new PendingRequest(
                    message.getSender(), allProviders.size()
            );

            pendingRequests.put(request.getRequestId(), pending);

            System.out.println("[PlannerAgent] Found "
                    + transportProviders.length + " transport provider(s) and "
                    + accommodationProviders.length
                    + " accommodation provider(s).");

            for (DFAgentDescription provider : allProviders) {
                AID providerAID = provider.getName();

                String conversationId = request.getRequestId()
                        + ":" + providerAID.getLocalName();

                conversationToRequest.put(
                        conversationId, request.getRequestId()
                );

                ACLMessage providerRequest =
                        new ACLMessage(ACLMessage.REQUEST);

                providerRequest.addReceiver(providerAID);
                providerRequest.setConversationId(conversationId);
                providerRequest.setContentObject(request);

                send(providerRequest);

                System.out.println("[PlannerAgent] Request sent to "
                        + providerAID.getLocalName());
            }

        } catch (Exception e) {
            System.err.println(
                    "[PlannerAgent] Error processing travel request."
            );
            e.printStackTrace();

            ACLMessage reply = message.createReply();
            reply.setPerformative(ACLMessage.FAILURE);
            reply.setContent("Could not process the travel request.");
            send(reply);
        }
    }

    // Searches the Directory Facilitator for a service type
    private DFAgentDescription[] findProviders(String serviceType)
            throws FIPAException {

        DFAgentDescription template = new DFAgentDescription();
        ServiceDescription service = new ServiceDescription();

        service.setType(serviceType);
        template.addServices(service);

        return DFService.search(this, template);
    }

    // Receives replies from transport and accommodation agents
    private void handleProviderReply(ACLMessage message) {

        String conversationId = message.getConversationId();

        String requestId =
                conversationToRequest.get(conversationId);

        if (requestId == null) {
            return;
        }

        PendingRequest pending =
                pendingRequests.get(requestId);

        if (pending == null) {
            conversationToRequest.remove(conversationId);
            return;
        }

        conversationToRequest.remove(conversationId);
        pending.receivedReplies++;

        String providerName = message.getSender().getLocalName();

        if (message.getPerformative() == ACLMessage.INFORM) {
            try {
                List<?> results =
                        (List<?>) message.getContentObject();

                for (Object result : results) {

                    if (result instanceof TransportOption) {
                        pending.transportOptions.add(
                                (TransportOption) result
                        );

                    } else if (result instanceof AccommodationOption) {
                        pending.accommodationOptions.add(
                                (AccommodationOption) result
                        );
                    }
                }

                System.out.println("[PlannerAgent] Received "
                        + results.size() + " option(s) from "
                        + providerName);

            } catch (Exception e) {
                System.err.println(
                        "[PlannerAgent] Error reading results from "
                                + providerName
                );
                e.printStackTrace();
            }

        } else if (message.getPerformative() == ACLMessage.FAILURE) {
            System.err.println("[PlannerAgent] " + providerName
                    + " failed: " + message.getContent());

        } else {
            System.out.println("[PlannerAgent] " + providerName
                    + " found no matching options.");
        }

        System.out.println("[PlannerAgent] Responses received: "
                + pending.receivedReplies + "/"
                + pending.expectedReplies);

        // Finish only after every provider has replied
        if (pending.receivedReplies >= pending.expectedReplies) {
            finishRequest(requestId, pending);
        }
    }

    // Sorts results and sends recommendations to UserAgent
    private void finishRequest(
            String requestId, PendingRequest pending) {

        pendingRequests.remove(requestId);

        System.out.println(
                "[PlannerAgent] All providers have replied."
        );

        // Sort transport options by price, duration and comfort
        pending.transportOptions.sort(
                Comparator.comparingDouble(
                        TransportOption::getPriceEur
                ).thenComparingInt(
                        TransportOption::getDurationMin
                ).thenComparing(
                        Comparator.comparingDouble(
                                TransportOption::getComfortScore
                        ).reversed()
                )
        );

        // Sort accommodation options by nightly price and rating
        pending.accommodationOptions.sort(
                Comparator.comparingDouble(
                        AccommodationOption::getNightlyPriceEur
                ).thenComparing(
                        Comparator.comparingDouble(
                                AccommodationOption::getRating
                        ).reversed()
                )
        );

        StringBuilder result = new StringBuilder();

        result.append("TRAVEL RECOMMENDATIONS\n");
        result.append("=====================\n\n");

        result.append("Request ID: ")
                .append(requestId)
                .append("\n\n");

        // Add transport recommendations
        result.append("TRANSPORT OPTIONS\n");
        result.append("-----------------\n");

        if (pending.transportOptions.isEmpty()) {
            result.append("No matching transport options found.\n");

        } else {
            int limit = Math.min(5,
                    pending.transportOptions.size());

            for (int i = 0; i < limit; i++) {
                result.append(i + 1)
                        .append(". ")
                        .append(pending.transportOptions.get(i))
                        .append("\n");
            }

            result.append("Total transport options found: ")
                    .append(pending.transportOptions.size())
                    .append("\n");
        }

        // Add accommodation recommendations
        result.append("\nACCOMMODATION OPTIONS\n");
        result.append("---------------------\n");

        if (pending.accommodationOptions.isEmpty()) {
            result.append("No matching accommodation options found.\n");

        } else {
            int limit = Math.min(5,
                    pending.accommodationOptions.size());

            for (int i = 0; i < limit; i++) {
                result.append(i + 1)
                        .append(". ")
                        .append(pending.accommodationOptions.get(i))
                        .append("\n");
            }

            result.append("Total accommodation options found: ")
                    .append(pending.accommodationOptions.size())
                    .append("\n");
        }

        // Send the complete recommendation to UserAgent
        ACLMessage reply = new ACLMessage(ACLMessage.INFORM);

        reply.addReceiver(pending.userAgent);
        reply.setConversationId(requestId);
        reply.setContent(result.toString());

        send(reply);

        System.out.println(
                "[PlannerAgent] Final recommendations sent to UserAgent."
        );
    }

    private void sendUserReply(
            ACLMessage originalMessage, String content) {

        ACLMessage reply = originalMessage.createReply();
        reply.setPerformative(ACLMessage.INFORM);
        reply.setContent(content);

        send(reply);
    }

    // Stores results while waiting for all providers
    private static class PendingRequest {

        private final AID userAgent;
        private final int expectedReplies;

        private int receivedReplies = 0;

        private final List<TransportOption> transportOptions =
                new ArrayList<>();

        private final List<AccommodationOption> accommodationOptions =
                new ArrayList<>();

        private PendingRequest(AID userAgent, int expectedReplies) {
            this.userAgent = userAgent;
            this.expectedReplies = expectedReplies;
        }
    }

    @Override
    protected void takeDown() {
        try {
            DFService.deregister(this);
        } catch (FIPAException e) {
            e.printStackTrace();
        }

        System.out.println("PlannerAgent stopped.");
    }
}
