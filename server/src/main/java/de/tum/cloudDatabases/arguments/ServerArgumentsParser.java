package de.tum.cloudDatabases.arguments;

import de.tum.cloudDatabases.cache.CacheMode;

import java.io.IOException;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.logging.*;

/**
 * <h3>ServerArgumentsParser</h3>
 * A utility class to parse and store the command-line arguments for the server.
 */
public class ServerArgumentsParser {
    private int port = 8080;
    private InetAddress address = null;
    private String bootstrapServerIP = "bootstrapServer";  //TODO in ms3
    private int bootstrapServerPort = 0;
    private String directory = "./store";
    private String logFile = "echo.log";
    private Level logLevel = Level.INFO;
    private int cacheSize = 100;
    private CacheMode cacheStrategy = CacheMode.LRU;
    private boolean displayHelp = false;

    /**
     * Constructs a ServerArgumentsParser instance and parses the command-line arguments.
     *
     * @param args The command-line arguments
     * @throws IllegalServerArgumentException if an invalid argument is passed or an argument's value is missing
     */
    public ServerArgumentsParser(String[] args) {
        for (int i = 0; i < args.length; i++) {
            String arg = args[i];
            ArgumentOption option = ArgumentOption.getOption(arg);
            if (option.requiresArgument()) {
                i++;
                if (i >= args.length) {
                    throw new IllegalServerArgumentException("Missing argument for option: " + arg);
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
                    throw new IllegalServerArgumentException("Unknown host: \"127.0.0.1\"", e);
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

    public String getBootstrapServerIP() {
        return bootstrapServerIP;
    }

    public int getBootstrapServerPort() {
        return bootstrapServerPort;
    }

    public String getDirectory() {
        return directory;
    }

    public String getLogFile() {
        return logFile;
    }

    public Level getLogLevel() {
        return logLevel;
    }

    public int getCacheSize() {
        return cacheSize;
    }

    public CacheMode getCacheStrategy() {
        return cacheStrategy;
    }


    public static String getServerHelp() {
        return """
                Valid server commands:
                -p <port>          Port number the server should listen to (default 8080)
                -a <address>       Address the server should listen to (default 127.0.0.1)
                -b <server>        Bootstrap server address for ECS (Milestone 3)
                -d <directory>     Directory for files (default store)
                -l <file>          Relative path of the logfile (default echo.log)
                -ll <level>        Loglevel, e.g., INFO, ALL, (default INFO)
                -c <size>          Size of the cache (default 100 keys)
                -s <strategy>      Cache displacement strategy, FIFO, LRU, LFU (default LRU)
                -h                 Show this help message""";
    }

    /**
     * Sets up logLevel, logFile, persistenceDirectory and boostrapServer
     *
     * @throws IOException if the file handler is invalid
     */
    public void setUp() throws IOException {

        //Set log level
        Logger root = Logger.getLogger("");
        root.setLevel(logLevel);
        for (Handler handler : root.getHandlers()) {
            handler.setLevel(logLevel);
            root.removeHandler(handler); //Do not log to stdout
        }

        //Set file for logging
        FileHandler fileTxt = new FileHandler(logFile);
        fileTxt.setFormatter(new SimpleFormatter());
        root.addHandler(fileTxt);

        //Create persistence directory
        Files.createDirectories(Paths.get(directory));
    }

    @Override
    public String toString() {
        return "ServerArgumentsParser{" +
                "port=" + port +
                ", address='" + address + '\'' +
                ", bootstrapServerIP='" + bootstrapServerIP + '\'' +
                ", bootstrapServerPort'" + bootstrapServerPort + '\'' +
                ", directory='" + directory + '\'' +
                ", logFile='" + logFile + '\'' +
                ", logLevel=" + logLevel +
                ", cacheSize=" + cacheSize +
                ", cacheStrategy=" + cacheStrategy +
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
     * {@link #BOOTSTRAP_SERVER}
     * {@link #CACHE_SIZE}
     * {@link #CACHE_STRATEGY}
     * {@link #HELP}
     * {@link #LOG_FILE}
     * {@link #LOG_LEVEL}
     * {@link #DIRECTORY}
     */
    private enum ArgumentOption {
        PORT("-p", true) {
            @Override
            public void parseArgument(String argValue, ServerArgumentsParser parser) {
                try {
                    parser.port = Integer.parseInt(argValue);
                } catch (NumberFormatException e) {
                    throw new IllegalServerArgumentException("Invalid port number: " + argValue, e);
                }
            }
        },
        ADDRESS("-a", true) {
            @Override
            public void parseArgument(String argValue, ServerArgumentsParser parser) {
                try {
                    parser.address = InetAddress.getByName(argValue);
                } catch (UnknownHostException e) {
                    throw new IllegalServerArgumentException("Unknown host: " + argValue, e);
                }
            }
        },
        BOOTSTRAP_SERVER("-b", true) {
            @Override
            public void parseArgument(String argValue, ServerArgumentsParser parser) {
                String[] parts = argValue.split(":");
                parser.bootstrapServerIP = parts[0];
                parser.bootstrapServerPort = Integer.parseInt(parts[1]);
            }
        },
        DIRECTORY("-d", true) {
            @Override
            public void parseArgument(String argValue, ServerArgumentsParser parser) {
                parser.directory = System.getProperty("user.dir") + "/" + argValue + "/";
            }
        },
        LOG_FILE("-l", true) {
            @Override
            public void parseArgument(String argValue, ServerArgumentsParser parser) {
                parser.logFile = argValue;
            }
        },
        LOG_LEVEL("-ll", true) {
            @Override
            public void parseArgument(String argValue, ServerArgumentsParser parser) {
                try {
                    parser.logLevel = Level.parse(argValue);
                } catch (Exception e) {
                    throw new IllegalServerArgumentException("The log level " + argValue + " is not valid");
                }
            }
        },
        CACHE_SIZE("-c", true) {
            @Override
            public void parseArgument(String argValue, ServerArgumentsParser parser) {
                try {
                    parser.cacheSize = Integer.parseInt(argValue);
                } catch (NumberFormatException e) {
                    throw new IllegalServerArgumentException("Invalid cache size: " + argValue, e);
                }
            }
        },
        CACHE_STRATEGY("-s", true) {
            @Override
            public void parseArgument(String argValue, ServerArgumentsParser parser) {
                try {
                    parser.cacheStrategy = CacheMode.valueOf(argValue);
                } catch (Exception e) {
                    throw new IllegalServerArgumentException("Invalid cache displacement strategy: " + argValue, e);
                }
            }
        },
        HELP("-h", false) {
            @Override
            public void parseArgument(String argValue, ServerArgumentsParser parser) {
                parser.displayHelp = true;
            }
        };

        private final String option;
        private final boolean requiresArgument;

        ArgumentOption(String option, boolean requiresArgument) {
            this.option = option;
            this.requiresArgument = requiresArgument;
        }

        public abstract void parseArgument(String argValue, ServerArgumentsParser parser);

        public static ArgumentOption getOption(String arg) {
            for (ArgumentOption option : ArgumentOption.values()) {
                if (option.option.equals(arg)) {
                    return option;
                }
            }
            throw new IllegalServerArgumentException("Invalid argument: " + arg);
        }

        public boolean requiresArgument() {
            return requiresArgument;
        }
    }
}
