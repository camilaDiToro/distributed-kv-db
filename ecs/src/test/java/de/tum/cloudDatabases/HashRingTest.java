package de.tum.cloudDatabases;

import de.tum.cloudDatabases.communication.IOECSSocket;
import de.tum.cloudDatabases.hashRing.HashRing;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.net.InetAddress;
import java.net.Socket;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)

public class HashRingTest {

    @Mock
    private Socket socket1;
    @Mock
    private Socket socket2;
    @Mock
    private Socket socket3;

    @Mock
    private InetAddress address1;
    @Mock
    private InetAddress address2;
    @Mock
    private InetAddress address3;

    @Test
    public void testInsert1() {
        // Mock the InetAddress and port values of the sockets
        when(socket1.getInetAddress()).thenReturn(address1);
        when(socket2.getInetAddress()).thenReturn(address2);
        when(socket3.getInetAddress()).thenReturn(address3);

        // Create the IOECSSocket objects using the mocked sockets
        IOECSSocket ioSocket1 = new IOECSSocket(socket1);
        IOECSSocket ioSocket2 = new IOECSSocket(socket2);
        IOECSSocket ioSocket3 = new IOECSSocket(socket3);
        ioSocket1.init("1234");
        ioSocket2.init("2345");
        ioSocket3.init("3456");

        // Create the HashRing object
        HashRing hashRing = new HashRing();

        // Insert the IOECSSocket objects into the HashRing
        hashRing.addServer(ioSocket1);
        hashRing.addServer(ioSocket2);
        hashRing.addServer(ioSocket3);

        // Test the order and start values of the nodes in the HashRing

        int s = hashRing.size();
        for(int i=0 ; i < s ; ++i){
            assertEquals(hashRing.get(i).getSocket().getMd5Hash(), hashRing.get((i+1)%s).getStart());
        }
    }

    @Test
    public void testInsert2() {
        // Mock the InetAddress and port values of the sockets
        when(socket1.getInetAddress()).thenReturn(address1);
        when(socket2.getInetAddress()).thenReturn(address2);
        when(socket3.getInetAddress()).thenReturn(address3);

        // Create the IOECSSocket objects using the mocked sockets
        IOECSSocket ioSocket1 = new IOECSSocket(socket1);
        IOECSSocket ioSocket2 = new IOECSSocket(socket2);
        IOECSSocket ioSocket3 = new IOECSSocket(socket3);
        ioSocket1.init("1111");
        ioSocket2.init("2222");
        ioSocket3.init("3333");

        // Create the HashRing object
        HashRing hashRing = new HashRing();

        // Insert the IOECSSocket objects into the HashRing
        hashRing.addServer(ioSocket1);
        hashRing.addServer(ioSocket2);
        hashRing.addServer(ioSocket3);

        // Test the order and start values of the nodes in the HashRing

        int s = hashRing.size();
        for(int i=0 ; i < s ; ++i){
            assertEquals(hashRing.get(i).getSocket().getMd5Hash(), hashRing.get((i+1)%s).getStart());
        }
    }

    @Test
    public void testRemove1First() {
        // Mock the InetAddress and port values of the sockets
        when(socket1.getInetAddress()).thenReturn(address1);
        when(socket2.getInetAddress()).thenReturn(address2);
        when(socket3.getInetAddress()).thenReturn(address3);

        // Create the IOECSSocket objects using the mocked sockets
        IOECSSocket ioSocket1 = new IOECSSocket(socket1);
        IOECSSocket ioSocket2 = new IOECSSocket(socket2);
        IOECSSocket ioSocket3 = new IOECSSocket(socket3);
        ioSocket1.init("1234");
        ioSocket2.init("2345");
        ioSocket3.init("3456");

        // Create the HashRing object
        HashRing hashRing = new HashRing();

        // Insert the IOECSSocket objects into the HashRing
        hashRing.addServer(ioSocket1);
        hashRing.addServer(ioSocket2);
        hashRing.addServer(ioSocket3);
        hashRing.removeServer(ioSocket1);

        // Test the order and start values of the nodes in the HashRing

        int s = hashRing.size();
        for(int i=0 ; i < s ; ++i){
            assertEquals(hashRing.get(i).getSocket().getMd5Hash(), hashRing.get((i+1)%s).getStart());
        }
    }

    @Test
    public void testRemove1Second() {
        when(socket1.getInetAddress()).thenReturn(address1);
        when(socket2.getInetAddress()).thenReturn(address2);
        when(socket3.getInetAddress()).thenReturn(address3);

        // Create the IOECSSocket objects using the mocked sockets
        IOECSSocket ioSocket1 = new IOECSSocket(socket1);
        IOECSSocket ioSocket2 = new IOECSSocket(socket2);
        IOECSSocket ioSocket3 = new IOECSSocket(socket3);
        ioSocket1.init("1234");
        ioSocket2.init("2345");
        ioSocket3.init("3456");

        // Create the HashRing object
        HashRing hashRing = new HashRing();

        // Insert the IOECSSocket objects into the HashRing
        hashRing.addServer(ioSocket1);
        hashRing.addServer(ioSocket2);
        hashRing.addServer(ioSocket3);
        hashRing.removeServer(ioSocket2);

        // Test the order and start values of the nodes in the HashRing

        int s = hashRing.size();
        for(int i=0 ; i < s ; ++i){
            assertEquals(hashRing.get(i).getSocket().getMd5Hash(), hashRing.get((i+1)%s).getStart());
        }
    }

    @Test
    public void testRemove1Last() {
        when(socket1.getInetAddress()).thenReturn(address1);
        when(socket2.getInetAddress()).thenReturn(address2);
        when(socket3.getInetAddress()).thenReturn(address3);

        // Create the IOECSSocket objects using the mocked sockets
        IOECSSocket ioSocket1 = new IOECSSocket(socket1);
        IOECSSocket ioSocket2 = new IOECSSocket(socket2);
        IOECSSocket ioSocket3 = new IOECSSocket(socket3);
        ioSocket1.init("1234");
        ioSocket2.init("2345");
        ioSocket3.init("3456");

        // Create the HashRing object
        HashRing hashRing = new HashRing();

        // Insert the IOECSSocket objects into the HashRing
        hashRing.addServer(ioSocket1);
        hashRing.addServer(ioSocket2);
        hashRing.addServer(ioSocket3);
        hashRing.removeServer(ioSocket3);

        // Test the order and start values of the nodes in the HashRing

        int s = hashRing.size();
        for(int i=0 ; i < s ; ++i){
            assertEquals(hashRing.get(i).getSocket().getMd5Hash(), hashRing.get((i+1)%s).getStart());
        }
    }

    @Test
    public void testRemove2() {
        when(socket1.getInetAddress()).thenReturn(address1);
        when(socket2.getInetAddress()).thenReturn(address2);
        when(socket3.getInetAddress()).thenReturn(address3);

        // Create the IOECSSocket objects using the mocked sockets
        IOECSSocket ioSocket1 = new IOECSSocket(socket1);
        IOECSSocket ioSocket2 = new IOECSSocket(socket2);
        IOECSSocket ioSocket3 = new IOECSSocket(socket3);
        ioSocket1.init("1234");
        ioSocket2.init("2345");
        ioSocket3.init("3456");

        // Create the HashRing object
        HashRing hashRing = new HashRing();

        // Insert the IOECSSocket objects into the HashRing
        hashRing.addServer(ioSocket1);
        hashRing.addServer(ioSocket2);
        hashRing.addServer(ioSocket3);
        hashRing.removeServer(ioSocket1);
        hashRing.removeServer(ioSocket3);

        // Test the order and start values of the nodes in the HashRing

        int s = hashRing.size();
        for(int i=0 ; i < s ; ++i){
            assertEquals(hashRing.get(i).getSocket().getMd5Hash(), hashRing.get((i+1)%s).getStart());
        }
        assertEquals(1,hashRing.size());
    }

    @Test
    public void testRemoveAll() {
        when(socket1.getInetAddress()).thenReturn(address1);
        when(socket2.getInetAddress()).thenReturn(address2);
        when(socket3.getInetAddress()).thenReturn(address3);

        // Create the IOECSSocket objects using the mocked sockets
        IOECSSocket ioSocket1 = new IOECSSocket(socket1);
        IOECSSocket ioSocket2 = new IOECSSocket(socket2);
        IOECSSocket ioSocket3 = new IOECSSocket(socket3);
        ioSocket1.init("1234");
        ioSocket2.init("2345");
        ioSocket3.init("3456");

        // Create the HashRing object
        HashRing hashRing = new HashRing();

        // Insert the IOECSSocket objects into the HashRing
        hashRing.addServer(ioSocket1);
        hashRing.addServer(ioSocket2);
        hashRing.addServer(ioSocket3);
        hashRing.removeServer(ioSocket1);
        hashRing.removeServer(ioSocket2);
        hashRing.removeServer(ioSocket3);

        // Test the order and start values of the nodes in the HashRing

        int s = hashRing.size();
        for(int i=0 ; i < s ; ++i){
            assertEquals(hashRing.get(i).getSocket().getMd5Hash(), hashRing.get((i+1)%s).getStart());
        }
    }

}
