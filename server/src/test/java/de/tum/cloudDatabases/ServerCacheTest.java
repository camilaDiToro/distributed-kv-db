package de.tum.cloudDatabases;

import de.tum.cloudDatabases.cache.KVCache;
import de.tum.cloudDatabases.communication.KVMessage;
import org.junit.jupiter.api.Test;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class ServerCacheTest {

    @Test
    public void putTest() throws IOException {
        KVCache<String, String> cache = new KVCache<>(1);
        KVMessage<String, String> response = cache.put("Key", "value", (k,v)->{});
        assertEquals(KVMessage.MessageStatus.PUT_SUCCESS, response.getMessageStatus());
        assertEquals("put_success Key", response.toString());
    }

    @Test
    public void updateTest() throws IOException {
        KVCache<String, String>cache = new KVCache<>(1);
        cache.put("Key", "value", (k,v)->{});
        KVMessage<String, String> response = cache.put("Key","newValue", (k,v)->{});
        assertEquals(KVMessage.MessageStatus.PUT_UPDATE, response.getMessageStatus());
        assertEquals("put_update Key", response.toString());
    }
    @Test
    public void getTest() throws IOException {
        KVCache<String, String> cache = new KVCache<>(1);
        cache.put("Key", "value", (k,v)->{});
        KVMessage<String, String> response = cache.get("Key");
        assertEquals(KVMessage.MessageStatus.GET_SUCCESS, response.getMessageStatus());
        assertEquals("get_success Key value", response.toString());
    }
    @Test
    public void deleteTest() throws IOException {
        KVCache<String, String> cache = new KVCache<>(1);
        cache.put("Key", "value", (k,v)->{});
        KVMessage<String, String> response = cache.delete("Key");
        assertEquals(KVMessage.MessageStatus.DELETE_SUCCESS, response.getMessageStatus());
        assertEquals("delete_success Key value", response.toString());
    }

    @Test
    public void getErrorTest(){
        KVCache<String, String> cache = new KVCache<>(1);
        KVMessage<String, String> response = cache.get("Key");
        assertEquals(KVMessage.MessageStatus.GET_ERROR, response.getMessageStatus());
        assertEquals("get_error Key", response.toString());
    }

    @Test
    public void cacheSizeTest() throws IOException {
        KVCache<String, String> cache = new KVCache<>(1);
        cache.put("Key", "value", (k,v)->{});
        cache.put("Key2", "value", (k,v)->{});
        KVMessage<String, String> response = cache.get("Key");
        assertEquals(KVMessage.MessageStatus.GET_ERROR, response.getMessageStatus());
        assertEquals("get_error Key", response.toString());
    }



}
