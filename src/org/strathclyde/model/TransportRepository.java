package org.strathclyde.model;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentSkipListMap;
import java.util.concurrent.atomic.AtomicInteger;

//This class is for the shared storage of every transport in the spaceport
//Many client threads use it at the same time, so it uses a thread-safe map
//The map is keyed by transport id and keeps transports in a stable id order.
public class TransportRepository {

    private final ConcurrentSkipListMap<String, Transport> transports = new ConcurrentSkipListMap<>();
    private int nextNumber = 1;

    private synchronized int getNextNumber() {
        return nextNumber++;
    }

    //Add existing transport, Ids must be unique. putIfAbsent checks and adds in one step so
    //two threads adding the same id at the same moment cannot both succeed
    public void addTransport(Transport transport) {
        if (transport == null) {
            throw new IllegalArgumentException("Transport is required");
        }
        if (transports.putIfAbsent(transport.getId(), transport) != null) {
            throw new IllegalArgumentException("Transport " + transport.getId() + " already exists");
        }
        transports.put(transport.getId(), transport);
    }

    //creates new empty transport with a unique generated id and stores it
    public Transport createTransport(int maxCapacity, LocalDateTime scheduledDeparture) {
        String id = "T" + getNextNumber();

        //skip ids already used, e.g. transports loaded from the save file
        while (transports.containsKey(id)) {
            id = "T" + nextNumber++;
        }

        //the id is now known to be free, so create the transport once
        //a new transport starts with 0 cargo.
        //Then store it in map for other threads to find using id.
        //finally, give the new transport back to the caller
        Transport transport = new Transport(id, maxCapacity, 0, scheduledDeparture);
        transports.put(id, transport);
        return transport;
    }

    //Returns the transport with this id or null
    public Transport findById(String id) {
        if (id == null) {
            return null;
        }
        return transports.get(id);
    }

    //Returns a list of all transports
    public List<Transport> getAllTransports() {
        return new ArrayList<>(transports.values());
    }
}
