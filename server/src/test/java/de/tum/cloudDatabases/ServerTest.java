package de.tum.cloudDatabases;

import org.junit.jupiter.api.*;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Socket;
import java.net.SocketException;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;

import static org.junit.jupiter.api.Assertions.*;

@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
public class ServerTest {
    private static final int CACHESIZE = 20;
    public static final String STORE_DIRECTORY = "testStore";
    private final Socket clientSocket = new Socket("0.0.0.0", 5555);
    private InputStream in;
    private OutputStream out;

    public ServerTest() throws IOException {
    }

    private String read() throws IOException {
        byte[] response = new byte[1024];
        int bytesRead = in.read(response);
        return new String(response, 0, bytesRead);
    }

    private void write(String message) throws IOException {
        out.write(message.getBytes());
        out.flush();
    }

    private void ignoreWelcomeMessage() throws IOException {
        read();
    }

    @BeforeAll
    public static void startServer() throws InterruptedException, IOException {
        removeWholeStore(); //to avoid issues with previous test runs
        String[] args = {
                "-a", "0.0.0.0",
                "-p", "5555",
                "-c", Integer.toString(CACHESIZE),
                "-d", STORE_DIRECTORY
        };

        // start server in new thread
        (new Thread(() -> ServerRunner.main(args))).start();
        // give the new thread time to start
        Thread.sleep(100);
    }

    @BeforeEach
    public void setStreams() throws IOException {
        this.in = this.clientSocket.getInputStream();
        this.out = this.clientSocket.getOutputStream();
    }

    @Test
    @Order(1)
    public void connectTest() {
        assertNotNull(clientSocket);
    }

    @Test
    @Order(1)
    public void disconnectTest() throws IOException {
        ignoreWelcomeMessage();
        clientSocket.close();
        SocketException exception = assertThrows(SocketException.class, () -> write("TEST"));
        assertEquals("Socket closed", exception.getMessage());
    }

    @Test
    @Order(2)
    public void welcomeMessageTest() throws IOException {
        byte[] response = new byte[1024];
        int bytesRead = in.read(response);
        String responseString = new String(response, 0, bytesRead);
        assertEquals("Connected.\r\n", responseString);
    }

    @Test
    @Order(3)
    public void nonExistingTest() throws IOException {
        ignoreWelcomeMessage();
        write("get NON_EXISTING_KEY");
        String actual = read();
        assertEquals("get_error NON_EXISTING_KEY\r\n", actual);
    }

    @Test
    @Order(3)
    public void setValueTest() throws IOException {
        ignoreWelcomeMessage();
        write("put key123456789abc value42");
        String actual = read();
        assertEquals("put_success key123456789abc\r\n", actual);
    }

    @Test
    @Order(4)
    public void getValueTest() throws IOException {
        ignoreWelcomeMessage();
        write("get key123456789abc");
        String actual = read();
        assertEquals("get_success key123456789abc value42\r\n", actual);
    }

    @Test
    @Order(5)
    public void updateValueTest() throws IOException {
        ignoreWelcomeMessage();
        // update response test
        write("put key123456789abc NEWVALUE");
        String actual = read();
        assertEquals("put_update key123456789abc\r\n", actual);

        // Test if actually updated
        write("get key123456789abc");
        actual = read();
        assertEquals("get_success key123456789abc NEWVALUE\r\n", actual);
    }

    @Test
    @Order(6)
    public void deleteValueTest() throws IOException {
        ignoreWelcomeMessage();
        // update response test
        write("delete key123456789abc");
        String actual = read();
        assertEquals("delete_success key123456789abc NEWVALUE\r\n", actual);

        // Test if actually deleted
        write("get key123456789abc");
        actual = read();
        assertEquals("get_error key123456789abc\r\n", actual);
    }

    @Test
    @Order(7)
    public void subfolderTest() throws IOException {
        ignoreWelcomeMessage();
        // put first value
        write("put subfolder/key VALUE1");
        String actual = read();
        assertEquals("put_success subfolder/key\r\n", actual);

        // Test if actually put
        write("get subfolder/key");
        actual = read();
        assertEquals("get_success subfolder/key VALUE1\r\n", actual);

        // update response test
        write("put subfolder/key VALUE2");
        actual = read();
        assertEquals("put_update subfolder/key\r\n", actual);

        // Test if actually updated
        write("get subfolder/key");
        actual = read();
        assertEquals("get_success subfolder/key VALUE2\r\n", actual);

        // test if says that it is deleted
        write("delete subfolder/key");
        actual = read();
        assertEquals("delete_success subfolder/key VALUE2\r\n", actual);

        // Test if actually deleted
        write("get subfolder/key");
        actual = read();
        assertEquals("get_error subfolder/key\r\n", actual);
    }

    @Test
    @Order(8)
    public void cacheOverflowTest() throws IOException {
        ignoreWelcomeMessage();
        for (int i = 0; i < CACHESIZE + 3; i++) {
            String key = "key" + i;
            String value = "VALUE" + i;
            //put the pair
            write("put " + key + " " + value);
            String actual = read();
            assertEquals("put_success " + key + "\r\n", actual);
            //check if put
            write("get " + key);
            actual = read();
            assertEquals("get_success " + key + " " + value + "\r\n", actual);
        }

        // Now the first value should not be in the cache anymore and still gettable
        write("get key0");
        String actual = read();
        assertEquals("get_success key0 VALUE0\r\n", actual);

        // update the second key and verify result
        write("put key1 newval");
        actual = read();
        assertEquals("put_update key1\r\n", actual);
        write("get key1");
        actual = read();
        assertEquals("get_success key1 newval\r\n", actual);

        // delete third key and verify result
        write("delete key2");
        actual = read();
        assertEquals("delete_success key2 VALUE2\r\n", actual);
        write("get key2");
        actual = read();
        assertEquals("get_error key2\r\n", actual);

    }

    @AfterAll
    public static void removeWholeStore() throws IOException {
        // source: https://www.baeldung.com/java-delete-directory
        Path pathToBeDeleted = Paths.get(STORE_DIRECTORY);
        if (!Files.exists(pathToBeDeleted)) {
            return;
        }

        Files.walkFileTree(pathToBeDeleted,
                new SimpleFileVisitor<>() {
                    @Override
                    public FileVisitResult postVisitDirectory(
                            Path dir, IOException exc) throws IOException {
                        Files.delete(dir);
                        return FileVisitResult.CONTINUE;
                    }

                    @Override
                    public FileVisitResult visitFile(
                            Path file, BasicFileAttributes attrs)
                            throws IOException {
                        Files.delete(file);
                        return FileVisitResult.CONTINUE;
                    }
                });

        assertFalse(Files.exists(pathToBeDeleted), "Directory still exists");
    }


}
