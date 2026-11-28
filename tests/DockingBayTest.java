import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.strathclyde.model.BayState;
import org.strathclyde.model.DockingBay;
import org.strathclyde.model.Transport;
import org.strathclyde.model.TransportState;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

class DockingBayTest {

    private final LocalDateTime departure =
            LocalDateTime.parse("2026-11-28T10:00");

    //Checks that a docking bay is created with the correct starting values.
    @Test
    void createDockingBaySuccessfully() {
        DockingBay bay = new DockingBay("B1");

        assertEquals("B1", bay.getId());
        Assertions.assertEquals(BayState.AVAILABLE, bay.getState());
        assertNull(bay.getAllocatedTransport());
    }

    //Checks that a docking bay cannot be created without a valid ID.
    @Test
    void createDockingBayWithInvalidId() {
        try {
            new DockingBay("");
            fail("Expected IllegalArgumentException");
        } catch (IllegalArgumentException e) {
            assertEquals("Docking bay id is required", e.getMessage());
        }
    }

    //Checks that a transport can be successfully assigned to an available bay.
    @Test
    void assignTransportSuccessfully() {
        DockingBay bay = new DockingBay("B1");
        Transport transport = new Transport("T1", 100, 0, departure);

        bay.assignBay(transport);

        assertEquals(BayState.OCCUPIED, bay.getState());
        assertEquals(transport, bay.getAllocatedTransport());
        assertEquals(bay, transport.getDockingBay());
        Assertions.assertEquals(TransportState.DOCKED, transport.getState());
    }

    //Checks that a transport cannot be assigned when the bay is already occupied.
    @Test
    void assignTransportWhenBayIsAlreadyOccupied() {
        DockingBay bay = new DockingBay("B1");

        Transport firstTransport = new Transport("T1", 100, 0, departure);
        Transport secondTransport = new Transport("T2", 100, 0, departure);

        bay.assignBay(firstTransport);

        try {
            bay.assignBay(secondTransport);
            fail("Expected IllegalArgumentException");
        } catch (IllegalArgumentException e) {
            assertEquals("Bay B1 is not available", e.getMessage());
        }

        assertEquals(firstTransport, bay.getAllocatedTransport());
    }

    //Checks that a transport can be released from its docking bay.
    @Test
    void releaseTransportSuccessfully() {
        DockingBay bay = new DockingBay("B1");
        Transport transport = new Transport("T1", 100, 0, departure);

        bay.assignBay(transport);
        bay.releaseBay(transport);

        assertEquals(BayState.AVAILABLE, bay.getState());
        assertNull(bay.getAllocatedTransport());
        assertNull(transport.getDockingBay());
    }

    //Checks that two occupied docking bays can exchange their transports.
    @Test
    void exchangeTransportsSuccessfully() {
        DockingBay firstBay = new DockingBay("B1");
        DockingBay secondBay = new DockingBay("B2");

        Transport firstTransport = new Transport("T1", 100, 0, departure);
        Transport secondTransport = new Transport("T2", 100, 0, departure);

        firstBay.assignBay(firstTransport);
        secondBay.assignBay(secondTransport);

        firstBay.exchangeBay(secondBay);

        assertEquals(secondTransport, firstBay.getAllocatedTransport());
        assertEquals(firstTransport, secondBay.getAllocatedTransport());

        assertEquals(secondBay, firstTransport.getDockingBay());
        assertEquals(firstBay, secondTransport.getDockingBay());

        assertEquals(BayState.OCCUPIED, firstBay.getState());
        assertEquals(BayState.OCCUPIED, secondBay.getState());
    }

    //Checks that an available docking bay can be closed and reopened.
    @Test
    void closeAndOpenBaySuccessfully() {
        DockingBay bay = new DockingBay("B1");

        bay.closeBay();

        assertEquals(BayState.CLOSED, bay.getState());

        bay.openBay();

        assertEquals(BayState.AVAILABLE, bay.getState());
    }
}
