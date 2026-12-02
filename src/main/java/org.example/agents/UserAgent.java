
package org.example.agents;

import jade.core.Agent;
import jade.core.behaviours.CyclicBehaviour;
import jade.core.behaviours.WakerBehaviour;
import jade.lang.acl.ACLMessage;
import jade.domain.DFService;
import jade.domain.FIPAException;
import jade.domain.FIPAAgentManagement.DFAgentDescription;
import jade.domain.FIPAAgentManagement.ServiceDescription;

import org.example.model.TravelRequest;

public class UserAgent extends Agent {

    @Override
    protected void setup() {
        System.out.println("UserAgent started: " + getLocalName());

        // Listen for replies from PlannerAgent
        addBehaviour(new CyclicBehaviour(this) {
            @Override
            public void action() {
                ACLMessage message = receive();

                if (message != null) {
                    System.out.println("Reply received from PlannerAgent:");
                    System.out.println(message.getContent());
                } else {
                    block();
                }
            }
        });

        // Wait until the other agents have registered in the DF
        addBehaviour(new WakerBehaviour(this, 2000) {
            @Override
            protected void onWake() {
                searchPlanner();
            }
        });
    }

    private void searchPlanner() {
        DFAgentDescription template = new DFAgentDescription();
        ServiceDescription service = new ServiceDescription();

        service.setType("planner-service");
        template.addServices(service);

        try {
            DFAgentDescription[] results =
                    DFService.search(this, template);

            if (results.length > 0) {
                System.out.println("PlannerAgent found!");

                // Create a complete travel request
                TravelRequest travelRequest = new TravelRequest(
                        "REQ001",       // Request ID
                        "Paris",        // Origin
                        "Rome",         // Destination
                        500.0,          // Maximum transport budget (EUR)
                        150.0,          // Maximum hotel price per night (EUR)
                        2,              // Number of nights
                        "ANY",          // Preferred mode: TRAIN, AIR or ANY
                        600,            // Maximum transport duration (minutes)
                        3.5,            // Minimum hotel rating
                        10.0,           // Maximum distance from city centre (km)
                        false           // Negotiation enabled
                );

                // Send the serialized TravelRequest object
                ACLMessage request = new ACLMessage(ACLMessage.REQUEST);
                request.addReceiver(results[0].getName());
                request.setConversationId(travelRequest.getRequestId());
                request.setContentObject(travelRequest);

                send(request);

                System.out.println("Travel request sent to PlannerAgent.");
                System.out.println("Route: " + travelRequest.getOrigin()
                        + " -> " + travelRequest.getDestination());

            } else {
                System.out.println("No PlannerAgent found in the DF.");
            }

        } catch (Exception e) {
            System.err.println("Error sending travel request:");
            e.printStackTrace();
        }
    }

    @Override
    protected void takeDown() {
        System.out.println("UserAgent stopped: " + getLocalName());
    }
}
