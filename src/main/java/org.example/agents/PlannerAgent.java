package org.example.agents;

import jade.core.Agent;
import jade.core.behaviours.CyclicBehaviour;
import jade.lang.acl.ACLMessage;
import jade.domain.DFService;
import jade.domain.FIPAException;
import jade.domain.FIPAAgentManagement.DFAgentDescription;
import jade.domain.FIPAAgentManagement.ServiceDescription;

public class PlannerAgent extends Agent {

    @Override
    protected void setup() {
        System.out.println("PlannerAgent started: " + getLocalName());

        // Register the PlannerAgent in the Directory Facilitator
        registerService();

        // Listen for incoming requests
        addBehaviour(new CyclicBehaviour(this) {
            @Override
            public void action() {
                ACLMessage message = receive();

                if (message != null) {
                    System.out.println("PlannerAgent received a message:");
                    System.out.println(message.getContent());

                    ACLMessage reply = message.createReply();
                    reply.setPerformative(ACLMessage.INFORM);
                    reply.setContent("PlannerAgent received your request successfully.");

                    send(reply);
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