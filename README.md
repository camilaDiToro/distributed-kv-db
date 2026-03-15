# Distributed Key-Value Database

This project is a Java implementation of a distributed key-value store built for a cloud databases course.

It includes:

- an `ecs` module that manages server membership and metadata
- a `server` module that stores data and replicates it across nodes
- a `client` module with a simple command-line interface
- a `benchmarking` module with partial benchmark scaffolding

At runtime, the system uses consistent hashing to decide which server is responsible for each key, replicates data to successor nodes, stores data on disk, and uses heartbeats to detect failed servers.

## What Is In This Repository

- `ecs/`: external configuration service (cluster coordinator)
- `server/`: storage server nodes
- `client/`: interactive CLI client
- `benchmarking/`: benchmark helpers and unfinished pub/sub benchmark code
- `docs/`: reports, presentation files, and additional project documentation


## Requirements

- Java 17
- Maven

Dockerfiles are also included for `ecs`, `server`, and `client`.

## Build

Build each module separately:

```bash
cd ecs
mvn package

cd ../server
mvn package

cd ../client
mvn package
```

## Run

### 1. Start the ECS

```bash
cd ecs
java -jar target/ecs-1.0-SNAPSHOT.jar -a 0.0.0.0 -p 6000
```

### 2. Start one or more servers

Example with three servers:

```bash
cd server
java -jar target/server-1.0-SNAPSHOT.jar -a 0.0.0.0 -p 6001 -b 127.0.0.1:6000 -d store1 -c 100 -s LRU
java -jar target/server-1.0-SNAPSHOT.jar -a 0.0.0.0 -p 6002 -b 127.0.0.1:6000 -d store2 -c 100 -s LRU
java -jar target/server-1.0-SNAPSHOT.jar -a 0.0.0.0 -p 6003 -b 127.0.0.1:6000 -d store3 -c 100 -s LRU
```

### 3. Start the client

```bash
cd client
java -jar target/client-1.0-SNAPSHOT.jar
```

Then use commands such as:

```text
connect 127.0.0.1 6001
put myKey hello
get myKey
delete myKey
disconnect
quit
```

## Client Commands

- `connect <host> <port>`
- `disconnect`
- `put <key> <value>`
- `get <key>`
- `delete <key>`
- `send <raw-message>`
- `logLevel <level>`
- `help`
- `quit`

## How It Works

- Keys are hashed with MD5.
- The ECS maintains a hash ring of active servers.
- Each key is routed to the server responsible for that hash range.
- Writes are replicated to successor nodes.
- Data is kept in memory with a cache and persisted to disk in the server store directory.
- Heartbeats are used so ECS can detect server failures and update metadata.

## Docker

There are example Docker commands in:

- `commands.txt`
- `server/commands.txt`
- `client/commands.txt`
