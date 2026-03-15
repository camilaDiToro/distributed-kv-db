package de.tum.cloudDatabases;

import de.tum.cloudDatabases.exceptions.EchoClientException;
import de.tum.cloudDatabases.exceptions.WrongArgumentsCountException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class ClientCommandsTest {
    @Mock
    private IOSocket socket;

    @Test
    public void testConnectCommand() {
        Command command = Command.CONNECT;
        String host = "localhost";
        String port = "8080";

        when(socket.isConnected()).thenReturn(false);
        when(socket.receive()).thenReturn("Connected successfully", "AB7EDFF3DF4D95EE39083A5BC9FD6B62,95D8A8520F468D0FF2E6CE82532E7222,172.17.0.1:6002;");

        String result = command.run(socket, host + " " + port, new Boolean[]{false});
        assertEquals("Connected successfully", result);

        verify(socket).connect(host, port);
        verify(socket, times(2)).receive();
    }

    @Test
    public void testConnectCommandWhenAlreadyConnected() {
        Command command = Command.CONNECT;
        String host = "localhost";
        String port = "8080";

        when(socket.isConnected()).thenReturn(true);

        String result = command.run(socket, host + " " + port, new Boolean[]{false});
        assertEquals("Already connected to a server, disconnect first", result);

        verify(socket).isConnected();
    }

    @Test
    public void testConnectCommandWithWrongArgumentsCount() {
        Command command = Command.CONNECT;
        String userInput = "localhost";

        Throwable exception = assertThrows(WrongArgumentsCountException.class,
                () -> command.run(socket, userInput, new Boolean[]{false}));

        assertEquals("Connect command expects 2 arguments", exception.getMessage());
    }


    @Test
    public void testDisconnectCommand() {
        Command command = Command.DISCONNECT;

        when(socket.isConnected()).thenReturn(true);

        String result = command.run(socket, "", new Boolean[]{false});
        assertEquals("Disconnected successfully\r\n", result);

        verify(socket).isConnected();
        verify(socket).disconnect();
    }

    @Test
    public void testLogLevelCommandWithValidLogLevel() {
        Command command = Command.LOGLEVEL;
        String userInput = "FINER";

        EchoClient.setUpLogging();

        Logger rootLogger = Logger.getLogger(EchoClient.class.getName());
        Level previousLevel = rootLogger.getLevel();

        String result = command.run(socket, userInput, new Boolean[]{false});

        assertEquals("loglevel set from " + previousLevel.getName() + " to FINER\r\n", result);
        assertEquals(Level.FINER, rootLogger.getLevel());
        for (Handler handler : rootLogger.getHandlers()) {
            assertEquals(Level.FINER, handler.getLevel());
        }

    }

    @Test
    public void testLogLevelCommandWithInvalidLogLevel() {
        Command command = Command.LOGLEVEL;
        String userInput = "INVALID";

        Throwable exception = assertThrows(EchoClientException.class,
                () -> command.run(socket, userInput, new Boolean[]{false}));

        assertEquals("The level INVALID is not valid", exception.getMessage());
    }

    @Test
    public void testPutCommandWithInvalidArguments() {
        Command command = Command.PUT;
        String userInput = "";

        when(socket.isConnected()).thenReturn(true);

        Throwable exception = assertThrows(WrongArgumentsCountException.class,
                () -> command.run(socket, userInput, new Boolean[]{false}));

        assertEquals("put command expects 2 arguments", exception.getMessage());
    }

    @Test
    public void testGetCommandWithInvalidArguments() {
        Command command = Command.GET;
        String userInput = "key extra";

        when(socket.isConnected()).thenReturn(true);

        Throwable exception = assertThrows(WrongArgumentsCountException.class,
                () -> command.run(socket, userInput, new Boolean[]{false}));

        assertEquals("get command expects 1 argument", exception.getMessage());
    }

    @Test
    public void testDeleteCommandWithInvalidArguments() {
        Command command = Command.DELETE;
        String userInput = "key extra";

        when(socket.isConnected()).thenReturn(true);

        Throwable exception = assertThrows(WrongArgumentsCountException.class,
                () -> command.run(socket, userInput, new Boolean[]{false}));

        assertEquals("delete command expects 1 argument", exception.getMessage());
    }

    @Test
    public void testHandleResponse() {
        // Set up the desired response sequence
        when(socket.receive())
                .thenReturn("server_stopped")
                .thenReturn("server_stopped")
                .thenReturn("response_2");

        doNothing().when(socket).println("put hello world");

        // Invoke the method under test
        String result = Command.performBackOff(socket, "put hello world", Command.PUT, "hello world");

        // Verify the expected interactions
        verify(socket, times(3)).println("put hello world");
        verify(socket, times(3)).receive();

        // Verify the expected result
        assertEquals("response_2", result);
    }

    @Test
    public void testKeyIsNotInRangeStartSmallerEnd() {
        String key = "0123456789ABCDEF";
        String start = "0123456789ABCDEF";
        String end = "FFFFFFFFFFFFFFFF";
        assertFalse(Command.isKeyInRange(key, start, end));
    }

    @Test
    public void testKeyIsInRangeStartSmallerEnd() {
        String key = "0123456789AFFFFF";
        String start = "0123456789ABCDEF";
        String end = "FFFFFFFFFFFFFFFF";
        assertTrue(Command.isKeyInRange(key, start, end));
    }

    @Test
    public void testKeyIsNotInRangeStartBiggerEnd() {
        String key = "FFDCBA9876543210";
        String start = "FFFFFFFFFFFFFFFF";
        String end = "FEDCBA9876543210";
        assertFalse(Command.isKeyInRange(key, start, end));
    }

    @Test
    public void testKeyIsInRangeStartBiggerEnd() {
        String key = "0123456789ABCDEA";
        String start = "FFFFFFFFFFFFFFFF";
        String end = "0123456789ABCDEF";
        assertTrue(Command.isKeyInRange(key, start, end));
    }


}
