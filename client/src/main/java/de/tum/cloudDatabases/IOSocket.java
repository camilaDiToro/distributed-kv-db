package de.tum.cloudDatabases;

import de.tum.cloudDatabases.exceptions.EchoClientException;
import de.tum.cloudDatabases.exceptions.InvalidPortException;

import java.io.*;
import java.net.Socket;
import java.net.UnknownHostException;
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
 * @since 2023-05-02
 */
public class IOSocket {
    private Socket clientSocket;
    private OutputStream out;
    private InputStream in;
    private boolean connected;


    private static final Logger logger = Logger.getLogger(EchoClient.class.getName());

    public IOSocket() {
        this.clientSocket = null;
        this.out = null;
        this.in = null;
        this.connected = false;
    }


    public void connect(String host, String port) {
        try {
            logger.log(Level.FINE, "Creating client socket");
            this.clientSocket = new Socket(host, Integer.parseInt(port));
            this.out = clientSocket.getOutputStream();
            this.in = clientSocket.getInputStream();
            this.connected = true;
            logger.log(Level.FINE, "Connection with socket established");
        } catch (IndexOutOfBoundsException | NumberFormatException | NullPointerException e) {
            throw new InvalidPortException("The port " + port + " is not valid");
        } catch (UnknownHostException e) {
            throw new EchoClientException("Don't know about host " + host);
        } catch (IOException e) {
            throw new EchoClientException("Couldn't get I/O for the connection to " + host);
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
            if (clientSocket != null) {
                clientSocket.close();
                clientSocket = null;
            }
            connected = false;
            logger.log(Level.FINER, "Disconnected successfully");
        } catch (IOException e) {
            throw new EchoClientException("Error while trying to disconnect from the server");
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
            throw new EchoClientException("There was a problem while reading the server socket", e);
        }
    }

    public void println(String msg) {
        logger.log(Level.FINE, "Sending message to the server", msg);
        send(msg.getBytes());
        logger.log(Level.FINE, "Message sent");
    }

    public boolean isConnected() {
        return connected;
    }

    public String getIP() {
        return clientSocket.getInetAddress().getHostAddress();
    }

    public int getPort() {
        return clientSocket.getPort();
    }

    private void send(byte[] message) {
        try {
            out.write(message);
            out.flush();
        } catch (IOException e) {
            throw new EchoClientException("Something went wrong while trying to send the message.");
        }
    }
}
