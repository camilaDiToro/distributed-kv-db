package de.tum.cloudDatabases.ECS;

import de.tum.cloudDatabases.exceptions.ECSException;

import java.io.IOException;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.logging.*;

public class ECSArgumentParser {
    private int port = 5678;
    private InetAddress address = null;
    private String logFile = "ecserver.log";
    private Level logLevel = Level.INFO;
    private boolean displayHelp = false;

    /**
     * Constructs a ECSArgumentParser instance and parses the command-line arguments.
     *
     * @param args The command-line arguments
     * @throws ECSException if an invalid argument is passed or an argument's value is missing
     */
    public ECSArgumentParser(String[] args) {
        for (int i = 0; i < args.length; i++) {
            String arg = args[i];
            ArgumentOption option = ArgumentOption.getOption(arg);
            if (option.requiresArgument()) {
                i++;
                if (i >= args.length) {
                    throw new ECSException("Missing argument for option: " + arg);
                }
                String argValue = args[i];
                option.parseArgument(argValue, this);
            } else {
                option.parseArgument(null, this);
            }
            if (address == null) {
                try {
                    this.address = InetAddress.getByName("127.0.0.1");
                } catch (UnknownHostException e) {
                    throw new ECSException("Unknown host: \"127.0.0.1\"", e);
                }
            }
        }
    }

    public int getPort() {
        return port;
    }

    public InetAddress getAddress() {
        return address;
    }

    public String getLogFile() {
        return logFile;
    }

    public Level getLogLevel() {
        return logLevel;
    }

    public static String getHelp() {
        return """
                Valid server commands:
                -p <port>          Port number the server should listen to (default 5678)
                -a <address>       Address the server should listen to (default 127.0.0.1)
                -l <file>          Relative path of the logfile (default ecserver.log)
                -ll <level>        Loglevel, e.g., INFO, ALL, (default INFO)
                -h                 Show this help message""";
    }

    /**
     * Sets up logLevel, logFile
     *
     * @throws IOException if the file handler is invalid
     */
    public void setUp() throws IOException {

        //Set log level
        Logger root = Logger.getLogger(ECServer.class.getName());
        root.setLevel(logLevel);
        for (Handler handler : root.getHandlers()) {
            handler.setLevel(logLevel);
            root.removeHandler(handler); //Do not log to stdout
        }

        //Set file for logging
        FileHandler fileTxt = new FileHandler(logFile);
        fileTxt.setFormatter(new SimpleFormatter());
        root.addHandler(fileTxt);

    }

    @Override
    public String toString() {
        return "ServerArgumentsParser{" +
                "port=" + port +
                ", address='" + address + '\'' +
                ", logFile='" + logFile + '\'' +
                ", displayHelp=" + displayHelp +
                '}';
    }

    public boolean displayHelp() {
        return displayHelp;
    }

    /**
     * <h3>ArgumentOption</h3>
     * Defines the possible command-line options for the server application:
     * {@link #PORT}
     * {@link #ADDRESS}
     * {@link #HELP}
     * {@link #LOG_FILE}
     * {@link #LOG_LEVEL}
     */
    private enum ArgumentOption {
        PORT("-p", true) {
            @Override
            public void parseArgument(String argValue, ECSArgumentParser parser) {
                try {
                    parser.port = Integer.parseInt(argValue);
                } catch (NumberFormatException e) {
                    throw new ECSException("Invalid port number: " + argValue, e);
                }
            }
        },
        ADDRESS("-a", true) {
            @Override
            public void parseArgument(String argValue, ECSArgumentParser parser) {
                try {
                    parser.address = InetAddress.getByName(argValue);
                } catch (UnknownHostException e) {
                    throw new ECSException("Unknown host: " + argValue, e);
                }
            }
        },
        LOG_FILE("-l", true) {
            @Override
            public void parseArgument(String argValue, ECSArgumentParser parser) {
                parser.logFile = argValue;
            }
        },
        LOG_LEVEL("-ll", true) {
            @Override
            public void parseArgument(String argValue, ECSArgumentParser parser) {
                try {
                    parser.logLevel = Level.parse(argValue);
                } catch (Exception e) {
                    throw new ECSException("The log level " + argValue + " is not valid");
                }
            }
        },
        HELP("-h", false) {
            @Override
            public void parseArgument(String argValue, ECSArgumentParser parser) {
                parser.displayHelp = true;
            }
        };

        private final String option;
        private final boolean requiresArgument;

        ArgumentOption(String option, boolean requiresArgument) {
            this.option = option;
            this.requiresArgument = requiresArgument;
        }

        public abstract void parseArgument(String argValue, ECSArgumentParser parser);

        public static ArgumentOption getOption(String arg) {
            for (ArgumentOption option : ArgumentOption.values()) {
                if (option.option.equals(arg)) {
                    return option;
                }
            }
            throw new ECSException("Invalid argument: " + arg);
        }

        public boolean requiresArgument() {
            return requiresArgument;
        }
    }
}

