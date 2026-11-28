import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.strathclyde.model.Transport;
import org.strathclyde.model.TransportRepository;
import org.strathclyde.model.TransportState;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TransportRepositoryTest {

    private final LocalDateTime departure =
            LocalDateTime.parse("2026-11-28T10:00");

    //Checks that a transport can be added to the repository.
    @Test
    void addTransportSuccessfully() {
        TransportRepository repository = new TransportRepository();
        Transport transport = new Transport("T1", 100, 0, departure);

        repository.addTransport(transport);

        assertEquals(transport, repository.findById("T1"));
    }

    //Checks that a null transport cannot be added.
    @Test
    void addNullTransport() {
        TransportRepository repository = new TransportRepository();

        try {
            repository.addTransport(null);
            fail("Expected IllegalArgumentException");
        } catch (IllegalArgumentException e) {
            assertEquals("Transport is required", e.getMessage());
        }
    }

    // Checks that duplicate transport IDs are rejected.
    @Test
    void addTransportWithDuplicateId() {
        TransportRepository repository = new TransportRepository();

        Transport firstTransport = new Transport("T1", 100, 0, departure);
        Transport secondTransport = new Transport("T1", 200, 0, departure);

        repository.addTransport(firstTransport);

        try {
            repository.addTransport(secondTransport);
            fail("Expected IllegalArgumentException");
        } catch (IllegalArgumentException e) {
            assertEquals("Transport T1 already exists", e.getMessage());
        }

        assertEquals(firstTransport, repository.findById("T1"));
    }

    //Checks that a new transport is created with a generated ID.
    @Test
    void createTransportSuccessfully() {
        TransportRepository repository = new TransportRepository();

        Transport transport = repository.createTransport(100, departure);

        assertEquals("T1", transport.getId());
        assertEquals(100, transport.getMaxCapacity());
        assertEquals(0, transport.getCurrentCargo());
        assertEquals(departure, transport.getScheduledDeparture());
        Assertions.assertEquals(TransportState.WAITING, transport.getState());

        assertEquals(transport, repository.findById("T1"));
    }

    //Checks that generated transport IDs increase when new transports are created.
    @Test
    void createMultipleTransportsWithUniqueIds() {
        TransportRepository repository = new TransportRepository();

        Transport firstTransport = repository.createTransport(100, departure);
        Transport secondTransport = repository.createTransport(200, departure);

        assertEquals("T1", firstTransport.getId());
        assertEquals("T2", secondTransport.getId());

        assertNotEquals(firstTransport.getId(), secondTransport.getId());
    }

    //Checks that all transports are returned from the repository.
    @Test
    void getAllTransportsSuccessfully() {
        TransportRepository repository = new TransportRepository();

        Transport firstTransport = new Transport("T1", 100, 0, departure);
        Transport secondTransport = new Transport("T2", 200, 0, departure);

        repository.addTransport(firstTransport);
        repository.addTransport(secondTransport);

        List<Transport> transports = repository.getAllTransports();

        assertEquals(2, transports.size());
        assertEquals(firstTransport, transports.get(0));
        assertEquals(secondTransport, transports.get(1));
    }
}
