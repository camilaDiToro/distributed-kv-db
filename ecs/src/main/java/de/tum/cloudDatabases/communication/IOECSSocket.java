package de.tum.cloudDatabases.communication;

import de.tum.cloudDatabases.ECS.ECServer;
import de.tum.cloudDatabases.exceptions.ECSException;
import de.tum.cloudDatabases.exceptions.HashRingException;

import java.io.*;
import java.net.Socket;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.logging.Level;
import java.util.logging.Logger;

public class IOECSSocket {
    private Socket socket;
    private OutputStream out;
    private InputStream in;
    private String md5Hash;
    private boolean connected;
    private boolean beat = true;
    private int beatsRequested = 0;
    private static final int MAX_BEAT_TRIES = 3;
    private String ip;
    private int port;



    private static final Logger logger = Logger.getLogger(ECServer.class.getName());

    public IOECSSocket(Socket socket) {
        try {
            logger.log(Level.FINE, "Getting io streams of KVServer socket");
            this.socket = socket;
            this.out = socket.getOutputStream();
            this.in = socket.getInputStream();
            this.connected = true;
            this.ip=socket.getInetAddress().getHostAddress();
            logger.log(Level.FINE, "io streams obtained successfully");
        } catch (IOException e) {
            throw new ECSException("Couldn't get io to connect to KVServer");
        }


    }

    public void init(String stringPort) {
        // https://www.baeldung.com/java-md5
        // MessageDigest is not thread-safe. Consequently, we should use a new instance
        // for every thread. Different servers in different threads will create HashRing nodes

        try {
            this.port = Integer.parseInt(stringPort);
            String toHash = ip + ":" + stringPort;
            MessageDigest messageDigest = MessageDigest.getInstance("MD5");
            messageDigest.update(toHash.getBytes());
            byte[] digest = messageDigest.digest();
            StringBuilder sb = new StringBuilder();
            for (byte b : digest) {
                sb.append(String.format("%02X", b));
            }
            this.md5Hash = sb.toString();

        } catch (NoSuchAlgorithmException e) {
            throw new HashRingException("Could not hash the server port and ip because MD5 is not a valid algorithm to hash", e);
        } catch (NumberFormatException e) {
            throw new ECSException("Invalid port: " + stringPort);
        }
    }


    public void disconnect() {
        if (!connected) {
            logger.log(Level.FINER, "There was no connection");
            return;
        }
        try {
            if (in != null) {
                in.close();
                in = null;
            }
            if (out != null) {
                out.close();
                out = null;
            }
            if (socket != null) {
                socket.close();
                socket = null;
            }
            connected = false;
            logger.log(Level.FINER, "Disconnected successfully");
        } catch (IOException e) {
            throw new ECSException("Error while trying to disconnect from the KVServer");
        }
    }

    public String receive() {
        byte[] response = new byte[1024];

        logger.log(Level.FINE, "Starting to readLine");
        try {
            int bytesRead = in.read(response);
            String receivedString = new String(response, 0, bytesRead);
            logger.log(Level.FINER, "Line read: " + receivedString);
            return receivedString;
        } catch (IOException e) {
            throw new ECSException("There was a problem while reading the KVServer socket", e);
        } catch (StringIndexOutOfBoundsException e) {
            return null;
        }
    }

    public void println(String msg) {
        logger.log(Level.FINE, "Sending message to the client");
        msg = msg + "\r\n";
        send(msg.getBytes());
        System.out.println("ECS sent " + msg);
        logger.log(Level.FINE, "Message sent");
    }

    public boolean isConnected() {
        return connected;
    }

    private void send(byte[] message) {
        try {
            out.write(message);
            out.flush();
        } catch (IOException e) {
            throw new ECSException("Something went wrong while trying to send a message.");
        }
    }

    public String getMd5Hash() {
        return md5Hash;
    }

    @Override
    public String toString() {
        return "IOECSSocket{" +
                "md5Hash=" + md5Hash +
                "ip=" + socket.getInetAddress().toString() +
                "port=" + socket.getPort() +
                '}';
    }

    public String getIp() {
        return ip;
    }

    public int getPort() {
        return port;
    }

    public boolean checkBeat(){
        if(beat){
            beat = false;
            beatsRequested = 0;
            return true;
        }
        beatsRequested++;
        return beatsRequested != MAX_BEAT_TRIES;
    }

    public void beat(){
        beat = true;
    }
}