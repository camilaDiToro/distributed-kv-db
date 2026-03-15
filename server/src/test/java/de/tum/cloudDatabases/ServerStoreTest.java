package de.tum.cloudDatabases;
import de.tum.cloudDatabases.cache.KVCache;
import de.tum.cloudDatabases.communication.KVMessage;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class ServerStoreTest {
    @Mock
    private KVCache<String, String> cache;

    private KVStore kvStore;
    private static final String STORE_DIRECTORY = ServerTest.STORE_DIRECTORY;
    private static final String KEY_1 = "testKey";
    private static final String VALUE = "testValue";
    private static final String START_1 = "FFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFF";
    private static final String END_1 = "24afda34e3f74e54b61a8e4cbe921650";
    private static final String START_2 = "A9153EFFC8FBB1957FB80AB49BDB4DF1";
    private static final String END_2 = "AB7EDFF3DF4D95EE39083A5BC9FD6B62";
    private static final String KEY_2 = "idontknow";

    @BeforeEach
    public void setup() throws IOException {
        kvStore = new KVStore(STORE_DIRECTORY, cache);
        kvStore.setStartWrite(START_1);
        kvStore.setEndWrite(END_1);

        // Create a test directory
        String testDirectoryPath = STORE_DIRECTORY;
        File testDirectory = new File(testDirectoryPath);
        if (!testDirectory.exists()) {
            Files.createDirectories(Paths.get(STORE_DIRECTORY));
        }

        // Create a test file inside the test directory
        File testFile = new File(testDirectoryPath + "/" + KEY_1);
        FileOutputStream outputStream = new FileOutputStream(testFile);
        outputStream.write(VALUE.getBytes());
        outputStream.close();
    }

    @Test
    public void testGetKVWriter() throws IOException {
        int INITIAL_CAPACITY = 10;
        KVStore kvStore = new KVStore(STORE_DIRECTORY, INITIAL_CAPACITY);
        KVWriter<String, String> kvWriter = kvStore.getKVWriter();
        String key = "key";
        String value = "value";

        kvWriter.write(key, value);

        File file = new File(STORE_DIRECTORY + "/" + key);
        assertTrue(file.exists());
        String fileContent = new String(Files.readAllBytes(file.toPath()));
        assertEquals(value, fileContent);
    }


    @Test
    public void getCacheTest() {
        when(cache.get("Key")).thenReturn(new KVMessage<>(KVMessage.MessageStatus.GET_SUCCESS,"Key","vaaal"));
        KVMessage<String, String> result = kvStore.get("Key");
        assertEquals(KVMessage.MessageStatus.GET_SUCCESS, result.getMessageStatus());
        assertEquals("get_success Key vaaal",result.toString());
    }

    @Test
    public void getNoCacheTest() {
        when(cache.get(KEY_1)).thenReturn(new KVMessage<>(KVMessage.MessageStatus.GET_ERROR, KEY_1, null));
        KVMessage<String, String> result = kvStore.get(KEY_1);
        assertEquals(KVMessage.MessageStatus.GET_SUCCESS, result.getMessageStatus());
        assertEquals("get_success testKey testValue",result.toString());
    }

    @Test
    public void getNonExistentTest() {
        when(cache.get("Key2")).thenReturn(new KVMessage<>(KVMessage.MessageStatus.GET_ERROR,"Key2", null));
        KVMessage<String, String> result = kvStore.get("Key2");
        assertEquals(KVMessage.MessageStatus.GET_ERROR, result.getMessageStatus());
        assertEquals("get_error Key2",result.toString());
    }


    @Test
    public void deleteNotInCacheTest() {
        when(cache.delete(KEY_1)).thenReturn(new KVMessage<>(KVMessage.MessageStatus.DELETE_ERROR, KEY_1, null));
        KVMessage<String, String> result = kvStore.delete(KEY_1);
        assertEquals(KVMessage.MessageStatus.DELETE_SUCCESS, result.getMessageStatus());
        assertEquals("delete_success testKey testValue",result.toString());
        Path path=Paths.get(STORE_DIRECTORY+"/"+ KEY_1);
        assertFalse(Files.exists(path));
    }


    @Test
    public void deleteCacheTest() {
        when(cache.delete(KEY_1)).thenReturn(new KVMessage<>(KVMessage.MessageStatus.DELETE_SUCCESS, KEY_1, VALUE));
        KVMessage<String, String> result = kvStore.delete(KEY_1);
        assertEquals(KVMessage.MessageStatus.DELETE_SUCCESS, result.getMessageStatus());
        assertEquals("delete_success testKey testValue",result.toString());
        Path path=Paths.get(STORE_DIRECTORY+"/"+ KEY_1);
        assertFalse(Files.exists(path));
    }

    @Test
    public void deleteNotResponsible() {
        kvStore.setStartWrite(START_2);
        kvStore.setEndWrite(END_2);

        KVMessage<String, String> result = kvStore.delete(KEY_2);
        assertEquals(KVMessage.MessageStatus.SERVER_NOT_RESPONSIBLE, result.getMessageStatus());
        assertEquals("server_not_responsible", result.toString());
    }

    @Test
    public void getNotResponsible() {
        kvStore.setStartWrite(START_2);
        kvStore.setEndWrite(END_2);

        KVMessage<String, String> result = kvStore.get(KEY_2);
        assertEquals(KVMessage.MessageStatus.SERVER_NOT_RESPONSIBLE, result.getMessageStatus());
        assertEquals("server_not_responsible", result.toString());
    }

    @Test
    public void putNotResponsible() {
        kvStore.setStartWrite(START_2);
        kvStore.setEndWrite(END_2);

        KVMessage<String, String> result = kvStore.put(KEY_2, VALUE);
        assertEquals(KVMessage.MessageStatus.SERVER_NOT_RESPONSIBLE, result.getMessageStatus());
        assertEquals("server_not_responsible", result.toString());
    }


    @AfterAll
    public static void removeStore() throws IOException {
        ServerTest.removeWholeStore();
    }

}
