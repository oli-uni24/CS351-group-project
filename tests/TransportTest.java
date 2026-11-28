import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.strathclyde.model.Transport;
import org.strathclyde.model.TransportState;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

class TransportTest {

    private final LocalDateTime departure =
            LocalDateTime.parse("2026-11-28T10:00");

    //Checks that a transport is created with the correct starting values.
    @Test
    void createTransportSuccessfully() {
        Transport transport = new Transport("T1", 100, 20, departure);

        assertEquals("T1", transport.getId());
        assertEquals(100, transport.getMaxCapacity());
        assertEquals(20, transport.getCurrentCargo());
        assertEquals(departure, transport.getScheduledDeparture());
        Assertions.assertEquals(TransportState.WAITING, transport.getState());
    }

    //Checks that a transport cannot be created without a valid ID.
    @Test
    void createTransportWithInvalidId() {
        try {
            new Transport("", 100, 0, departure);
            fail("Expected IllegalArgumentException");
        } catch (IllegalArgumentException e) {
            assertEquals("Transport id is required", e.getMessage());
        }
    }

    //Checks that a transport cannot have negative capacity.
    @Test
    void createTransportWithNegativeCapacity() {
        try {
            new Transport("T1", -10, 0, departure);
            fail("Expected IllegalArgumentException");
        } catch (IllegalArgumentException e) {
            assertEquals("Max capacity cannot be negative", e.getMessage());
        }
    }

    //Checks that cargo can only be added when the transport is in a valid state.
    @Test
    void addCargoSuccessfully() {
        Transport transport = new Transport("T1", 100, 20, departure);
        transport.setState(TransportState.DOCKED);

        int result = transport.addCargo(30);

        assertEquals(50, result);
        assertEquals(50, transport.getCurrentCargo());
    }

    //Checks that cargo cannot exceed the transport's maximum capacity.
    @Test
    void addCargoBeyondCapacity() {
        Transport transport = new Transport("T1", 100, 90, departure);
        transport.setState(TransportState.DOCKED);

        try {
            transport.addCargo(20);
            fail("Expected IllegalArgumentException");
        } catch (IllegalArgumentException e) {
            assertEquals("Not enough capacity on T1", e.getMessage());
        }
    }

    //Checks that cargo can be removed successfully.
    @Test
    void removeCargoSuccessfully() {
        Transport transport = new Transport("T1", 100, 50, departure);
        transport.setState(TransportState.DOCKED);

        int result = transport.removeCargo(20);

        assertEquals(30, result);
        assertEquals(30, transport.getCurrentCargo());
    }

    //Checks that cargo cannot be removed when there isn't enough available.
    @Test
    void removeMoreCargoThanAvailable() {
        Transport transport = new Transport("T1", 100, 20, departure);
        transport.setState(TransportState.DOCKED);

        try {
            transport.removeCargo(30);
            fail("Expected IllegalArgumentException");
        } catch (IllegalArgumentException e) {
            assertEquals("Not enough cargo on T1", e.getMessage());
        }
    }

    //Checks that invalid state transitions are rejected.
    @Test
    void rejectInvalidStateTransition() {
        Transport transport = new Transport("T1", 100, 0, departure);

        try {
            transport.setState(TransportState.READY);
            fail("Expected IllegalArgumentException");
        } catch (IllegalArgumentException e) {
            assertEquals(
                    "Invalid transport state transition from WAITING to READY",
                    e.getMessage()
            );
        }
    }
}
