package org.example.agents;

import jade.core.Agent;
import jade.core.behaviours.CyclicBehaviour;
import jade.domain.DFService;
import jade.domain.FIPAAgentManagement.DFAgentDescription;
import jade.domain.FIPAAgentManagement.ServiceDescription;
import jade.domain.FIPAException;
import jade.lang.acl.ACLMessage;
import jade.lang.acl.MessageTemplate;
import org.example.model.AccommodationOption;
import org.example.model.TravelRequest;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Serializable;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public class AccommodationAgent extends Agent {
    private String assignedRegion; // "WEST" or "EAST"
    private List<AccommodationOption> dataset = new ArrayList<>();
    private Map<String, ActiveOffer> activeOffers = new HashMap<>();

    private record ActiveOffer(String propertyId, double nightlyPrice) {}

    @Override
    protected void setup() {
        Object[] args = getArguments();
        assignedRegion = (args != null && args.length > 0)
                ? args[0].toString().trim().toUpperCase()
                : "ANY";

        loadDataset("/data/europe_travel_accommodation.csv");
        registerInDF();

        System.out.println("[" + getLocalName() + "] Ready. Region: " + assignedRegion
                + " | Loaded options: " + dataset.size());

        addBehaviour(new HandleSearchBehaviour());
        addBehaviour(new HandleNegotiationBehaviour());
    }

    private String mapCityToRegion(String city) {
        if (city == null) {
            return "OTHER";
        }
        switch (city.trim().toLowerCase()) {
            case "amsterdam":
            case "barcelona":
            case "berlin":
            case "munich":
            case "paris":
            case "rome":
                return "WEST";
            case "budapest":
            case "gdansk":
            case "krakow":
            case "prague":
            case "vienna":
            case "warsaw":
                return "EAST";
            default:
                return "OTHER";
        }
    }

    private void loadDataset(String resourcePath) {
        InputStream is = getClass().getResourceAsStream(resourcePath);
        if (is == null) {
            System.err.println("[" + getLocalName() + "] Resource not found: " + resourcePath);
            return;
        }

        try (BufferedReader reader = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
            reader.readLine();
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.trim().isEmpty()) {
                    continue;
                }
                String[] columns = line.split(",", -1);
                String city = columns[2].trim();
                String region = mapCityToRegion(city);

                if (assignedRegion.equals("ANY") || region.equalsIgnoreCase(assignedRegion)) {
                    dataset.add(new AccommodationOption(columns, region));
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
        sd.setType("accommodation-service");
        sd.setName("accommodation-" + assignedRegion.toLowerCase());
        dfd.addServices(sd);

        try {
            DFService.register(this, dfd);
        } catch (FIPAException fe) {
            fe.printStackTrace();
        }
    }

    public List<AccommodationOption> searchOptions(TravelRequest req) {
        return dataset.stream()
                .filter(opt -> opt.getCity().equalsIgnoreCase(req.getDestination()))
                .filter(opt -> opt.getRating() >= req.getMinHotelRating())
                .filter(opt -> opt.getDistanceCenterKm() <= req.getMaxCenterDistanceKm())
                .filter(opt -> {
                    boolean canNegotiate = req.isNegotiationEnabled() && opt.isNegotiationEnabled();
                    double lowestPrice = canNegotiate
                            ? opt.getMinPricePerNightEur()
                            : opt.getNightlyPriceEur();
                    return lowestPrice <= req.getMaxHotelPerNightEur();
                })
                .collect(Collectors.toList());
    }

    private class HandleSearchBehaviour extends CyclicBehaviour {
        @Override
        public void action() {
            ACLMessage msg = myAgent.receive(MessageTemplate.MatchPerformative(ACLMessage.REQUEST));
            if (msg != null) {
                try {
                    TravelRequest req = (TravelRequest) msg.getContentObject();
                    System.out.println("[" + getLocalName() + "] Received search request " + req.getRequestId()
                            + " for destination: " + req.getDestination());

                    List<AccommodationOption> matches = searchOptions(req);
                    ACLMessage reply = msg.createReply();

                    if (!matches.isEmpty()) {
                        reply.setPerformative(ACLMessage.INFORM);
                        reply.setContentObject((Serializable) matches);
                        System.out.println("[" + getLocalName() + "] Found " + matches.size()
                                + " match(es). Sending INFORM.");
                    } else {
                        reply.setPerformative(ACLMessage.REFUSE);
                        reply.setContent("No matching " + assignedRegion + " accommodation options found.");
                        System.out.println("[" + getLocalName() + "] No matches. Sending REFUSE.");
                    }
                    send(reply);
                } catch (Exception e) {
                    e.printStackTrace();
                    ACLMessage failure = msg.createReply();
                    failure.setPerformative(ACLMessage.FAILURE);
                    failure.setContent("Could not process the accommodation search.");
                    send(failure);
                }
            } else {
                block();
            }
        }
    }

    private class HandleNegotiationBehaviour extends CyclicBehaviour {
        @Override
        public void action() {
            MessageTemplate mt = MessageTemplate.or(
                    MessageTemplate.or(
                            MessageTemplate.MatchPerformative(ACLMessage.CFP),
                            MessageTemplate.MatchPerformative(ACLMessage.PROPOSE)
                    ),
                    MessageTemplate.or(
                            MessageTemplate.MatchPerformative(ACLMessage.ACCEPT_PROPOSAL),
                            MessageTemplate.MatchPerformative(ACLMessage.REJECT_PROPOSAL)
                    )
            );

            ACLMessage msg = myAgent.receive(mt);
            if (msg == null) {
                block();
                return;
            }

            ACLMessage reply = msg.createReply();
            String convId = msg.getConversationId();

            switch (msg.getPerformative()) {
                case ACLMessage.CFP:
                case ACLMessage.PROPOSE: {
                    String propertyId;
                    double buyerTarget;
                    try {
                        String[] parts = msg.getContent().split(";");
                        propertyId = parts[0].trim();
                        buyerTarget = Double.parseDouble(parts[1].trim());
                    } catch (NullPointerException | ArrayIndexOutOfBoundsException | NumberFormatException e) {
                        reply.setPerformative(ACLMessage.NOT_UNDERSTOOD);
                        reply.setContent("Expected format: propertyId;targetNightlyPrice");
                        break;
                    }

                    AccommodationOption opt = dataset.stream()
                            .filter(o -> o.getPropertyId().equalsIgnoreCase(propertyId))
                            .findFirst()
                            .orElse(null);

                    if (opt == null) {
                        reply.setPerformative(ACLMessage.REFUSE);
                        reply.setContent("Unknown propertyId: " + propertyId);
                        break;
                    }

                    ActiveOffer previous = activeOffers.get(convId);
                    double currentOffer = previous != null && previous.propertyId().equals(opt.getPropertyId())
                            ? previous.nightlyPrice()
                            : opt.getNightlyPriceEur();
                    double floorPrice = opt.getMinPricePerNightEur();

                    if (!opt.isNegotiationEnabled()) {
                        if (buyerTarget >= opt.getNightlyPriceEur()) {
                            activeOffers.put(convId, new ActiveOffer(opt.getPropertyId(), opt.getNightlyPriceEur()));
                            reply.setPerformative(ACLMessage.PROPOSE);
                            reply.setContent(propertyId + ";" + formatPrice(opt.getNightlyPriceEur()));
                        } else {
                            activeOffers.remove(convId);
                            reply.setPerformative(ACLMessage.REJECT_PROPOSAL);
                            reply.setContent("Negotiation disabled; fixed price is " + formatPrice(opt.getNightlyPriceEur()));
                        }
                        break;
                    }

                    if (buyerTarget >= currentOffer) {
                        activeOffers.put(convId, new ActiveOffer(opt.getPropertyId(), currentOffer));
                        reply.setPerformative(ACLMessage.PROPOSE);
                        reply.setContent(propertyId + ";" + formatPrice(currentOffer));
                    } else if (buyerTarget >= floorPrice) {
                        double counterOffer = Math.max(floorPrice, (currentOffer + buyerTarget) / 2.0);
                        activeOffers.put(convId, new ActiveOffer(opt.getPropertyId(), counterOffer));
                        reply.setPerformative(ACLMessage.PROPOSE);
                        reply.setContent(propertyId + ";" + formatPrice(counterOffer));
                    } else {
                        activeOffers.remove(convId);
                        reply.setPerformative(ACLMessage.REJECT_PROPOSAL);
                        reply.setContent("Offer for " + propertyId + " is too low.");
                    }
                    break;
                }
                case ACLMessage.ACCEPT_PROPOSAL: {
                    ActiveOffer accepted = activeOffers.remove(convId);
                    if (accepted == null) {
                        reply.setPerformative(ACLMessage.FAILURE);
                        reply.setContent("No active offer to accept.");
                    } else {
                        reply.setPerformative(ACLMessage.INFORM);
                        reply.setContent("CONFIRMED;" + formatPrice(accepted.nightlyPrice()));
                    }
                    break;
                }
                case ACLMessage.REJECT_PROPOSAL: {
                    activeOffers.remove(convId);
                    return;
                }
            }

            send(reply);
        }

        private String formatPrice(double value) {
            return String.format(java.util.Locale.US, "%.2f", value);
        }
    }

    @Override
    protected void takeDown() {
        try {
            DFService.deregister(this);
        } catch (FIPAException ignored) {
        }
        System.out.println("[" + getLocalName() + "] Terminating.");
    }
}