package org.example.agents;

import jade.core.Agent;
import jade.core.behaviours.CyclicBehaviour;
import jade.lang.acl.ACLMessage;
import jade.domain.DFService;
import jade.domain.FIPAException;
import jade.domain.FIPAAgentManagement.DFAgentDescription;
import jade.domain.FIPAAgentManagement.ServiceDescription;
import jade.core.behaviours.WakerBehaviour;

public class UserAgent extends Agent {

    @Override
    protected void setup() {
        System.out.println("UserAgent started: " + getLocalName());

        // Listen for replies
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

        // Find PlannerAgent in the DF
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

                ACLMessage request = new ACLMessage(ACLMessage.REQUEST);
                request.addReceiver(results[0].getName());

                request.setContent(
                        "Travel request: Paris to Rome, budget 500 EUR"
                );

                send(request);

                System.out.println("Request sent to PlannerAgent.");
            } else {
                System.out.println("No PlannerAgent found in the DF.");
            }

        } catch (FIPAException e) {
            e.printStackTrace();
        }
    }

    @Override
    protected void takeDown() {
        System.out.println("UserAgent stopped: " + getLocalName());
    }
}