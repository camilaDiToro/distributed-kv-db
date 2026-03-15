package de.tum.cloudDatabases.communication;


import de.tum.cloudDatabases.KVServer;
import de.tum.cloudDatabases.exceptions.IOServerSocketException;

import java.io.*;
import java.net.Socket;
import java.util.logging.Level;
import java.util.logging.Logger;


/**
 * <h1>IO Socket wrapper</h1>
 * Wrapper to handle socket IO
 *
 * @author Haidari Roland
 * @author Di Toro Camila
 * @author Eckert Leo
 * @version 1.0
 * @since 2023-05-14
 */
public class IOServerSocket {
    private Socket socket;
    private OutputStream out;
    private InputStream in;
    private boolean connected;


    private static final Logger logger = Logger.getLogger(KVServer.class.getName());

    public IOServerSocket(Socket socket) {
        try {
            logger.log(Level.FINE, "Getting io streams of client socket");
            this.socket = socket;
            this.out = socket.getOutputStream();
            this.in = socket.getInputStream();
            this.connected = true;
            logger.log(Level.FINE, "io streams obtained successfully");
        } catch (IOException e) {
            throw new IOServerSocketException("Couldn't get io to connect to client");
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
            throw new IOServerSocketException("Error while trying to disconnect from the client");
        }
    }

    public String receive() {
        byte[] response = new byte[1024];

        logger.log(Level.FINE, "Starting to readLine");
        try {
            int bytesRead = in.read(response);

            String receivedString = new String(response, 0, bytesRead);
            logger.log(Level.FINER, "Line read: " + receivedString);
            //System.out.println("KVServer received " + receivedString);
            return receivedString;
        } catch (IOException e) {
            throw new IOServerSocketException("There was a problem while reading the client socket", e);
        } catch (StringIndexOutOfBoundsException e) {
            return null;
        }
    }

    public void println(String msg) {
        logger.log(Level.INFO, "sending: " + msg);
        msg = msg + "\r\n";
        send(msg.getBytes());
        //System.out.println("KVServer sent " + msg);
        logger.log(Level.INFO, "Message sent");
    }

    public boolean isConnected() {
        return connected;
    }

    private void send(byte[] message) {
        try {
            out.write(message);
            out.flush();
        } catch (IOException e) {
            throw new IOServerSocketException("Something went wrong while trying to send a message.");
        }
    }

    public void sendObject(Object o) {
        logger.log(Level.INFO, "sending object");
        try {
            System.out.println("Sending: " + o);
            ObjectOutputStream osw = new ObjectOutputStream(this.out);
            osw.writeObject(o);
            osw.flush();
        } catch (IOException e) {
            throw new IOServerSocketException("Something went wrong while trying to send a message.");
        }
    }

    public Object receiveObject() {
        logger.log(Level.INFO, "receiving object");
        try {
            ObjectInputStream isr = new ObjectInputStream(this.in);
            return isr.readObject();
        } catch (IOException e) {
            throw new IOServerSocketException("Something went wrong while trying to send a message.");
        } catch (ClassNotFoundException e) {
            throw new RuntimeException(e);
        }
    }
}
