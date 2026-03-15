# Detailed Description of the Project

## What This Repository Actually Contains

This repository is a Java implementation of a distributed key-value database developed across several course milestones.

From the code in this branch, the implemented runtime system is:

- A client CLI
- An ECS coordinator that manages membership and metadata
- Multiple storage servers
- Consistent hashing for key placement
- Replication to two successor servers
- Disk persistence plus an in-memory cache
- Failure detection with heartbeats
- Server join, controlled leave, and basic failure recovery

The repository also contains milestone 5 documents (`docs/MS5_Report.pdf`, `docs/MS5_Presentation.pdf`) and a `benchmarking` module that references pub/sub benchmarking, but the pub/sub feature itself is not implemented in the runtime Java code in this branch. There are no `SUBSCRIBE`, `UNSUBSCRIBE`, `NOTIFY`, or notification-server commands in `client/src/main/java`, `server/src/main/java`, or `ecs/src/main/java`.

So the safest interpretation is:

- The code in this branch is effectively the milestone 4 distributed database implementation.
- The milestone 5 notification system is described in the report, but not present here as executable code.

## Repository Structure

- `client/`: interactive command-line client
- `server/`: storage server nodes
- `ecs/`: external configuration service that manages the hash ring
- `benchmarking/`: partial benchmark harness, including unfinished pub/sub benchmark stubs
- `docs/`: reports and presentation material

## High-Level Architecture

The system has three runtime roles:

1. `ECS`
   Keeps track of all active storage servers, computes the hash ring, assigns key ranges, and tells servers how to rebalance data when nodes join or leave.

2. `KVServer`
   Stores key-value pairs, serves client requests, persists data to disk, caches hot data in memory, replicates writes to two successors, and communicates with ECS.

3. `EchoClient`
   Connects to one server, requests cluster metadata, hashes keys locally, and routes each `put`, `get`, or `delete` to the responsible server.

At a high level:

- Clients work with plain keys such as `user42`.
- Both client and server hash those keys with MD5.
- The hash determines the responsible server on the ring.
- The responsible server stores the primary copy.
- The next two servers on the ring keep replica copies.

## Consistent Hashing

### Hashes Used

The code uses MD5 in two places:

- Server identity hash: `MD5("<server-ip>:<server-port>")`
- Key hash: `MD5("<key>")`

All hashes are uppercase hexadecimal strings.

### Ring Representation

The ECS stores servers in a sorted circular list called `HashRing`.

Each server node has:

- `start`: start of its write interval
- `end`: implicitly its own server hash

The interval logic is:

- A server owns keys in `(start, end]`
- If `start < end`, the interval is normal
- If `start > end`, the interval wraps around the end of the hash space
- If `start == end`, that means one-server ring, so the server owns everything

This same interval logic is used both on the client side and the server side.

### Why Consistent Hashing Matters Here

Consistent hashing means adding or removing one server only changes ownership for a portion of the hash space, not the whole dataset.

That is why the ECS can rebalance only the affected ranges when topology changes.

## ECS: What It Does

The ECS runs a TCP server and waits for storage servers to connect.

Its responsibilities are:

- accept new servers
- assign their write range
- tell existing servers when ranges change
- trigger data transfer when a server joins or leaves
- maintain cluster metadata strings used by clients
- update replication/read-range configuration
- detect failed servers through heartbeats

### ECS Startup

The ECS entry point is `de.tum.cloudDatabases.ECSRunner`, which runs `ECServer`.

It accepts arguments:

- `-p <port>`: listening port, default `5678`
- `-a <address>`: bind address, default `127.0.0.1`
- `-l <file>`: log file
- `-ll <level>`: log level
- `-h`: help

### ECS Command Protocol

Servers talk to ECS using text commands:

- `CONNECT <ip> <port>`
- `DELETE`
- `BEAT`

### How a Server Is Added

When a KV server starts, it connects to ECS and sends:

`CONNECT <its-ip> <its-port>`

The ECS then:

1. Wraps that socket in `IOECSSocket`.
2. Computes the server's MD5 hash from `ip:port`.
3. Inserts the server into the sorted hash ring.
4. Computes its write range.
5. Sends `ADD_SUCCESS <start> <end>` to the new server.
6. Finds the next server on the ring, whose range has shrunk.
7. Sends that next server `ADD_UPDATE <newStart> <newServerIp> <newServerPort>`.
8. Waits for the new server to confirm transfer with `CONNECT_SUCCESS`.
9. If the cluster has at least 3 servers, configures replication/read ranges too.
10. Broadcasts updated metadata to all servers using `UPDATE_OTHERS`.

### How Rebalancing on Join Works

When a new server joins, only the successor server needs to give up part of its primary range.

That successor:

- locks writes
- computes all keys that are no longer in its own write range
- opens a direct TCP connection to the new server
- sends the moved data as a serialized `ArrayList<KVObject<String,String>>`
- deletes those transferred primary keys locally

After that, ECS updates replication metadata so the system again has up to 3 copies per key.

### How a Server Is Removed Cleanly

On shutdown, a server:

1. persists its cache to disk
2. marks itself write-locked
3. sends `DELETE` to ECS

The ECS then:

1. removes the server from the hash ring
2. finds the next server that will inherit the leaving server's primary range
3. sends the leaving server `DELETE_SUCCESS <receiverIp> <receiverPort>`

The leaving server then:

1. gathers all local data
2. opens a direct TCP connection to the receiver
3. sends `DELETE_UPDATE <oldStart>`
4. sends all data as a serialized object
5. waits for `SUCCESS`
6. replies `SUCCESS` to ECS and disconnects

ECS then updates everyone else's metadata and, if necessary, updates replica assignments.

### Failure Detection

Each KV server starts a heartbeat scheduler that periodically sends `BEAT` to ECS.

The ECS tracks a boolean beat flag per server socket.

Mechanically:

- KV server sends `BEAT` every 700 ms.
- ECS checker runs every 700 ms.
- If a beat was seen, the socket is marked healthy.
- If not, ECS increments a missed counter.
- After 3 missed checks, ECS considers the server failed and removes it from the ring.

So recovery from failure is based on heartbeat timeout and ring reconfiguration, not on explicit consensus or quorum logic.

## KV Server: What It Does

Each storage server is both:

- a data node
- a small command server for clients and peer servers

The entry point is `de.tum.cloudDatabases.ServerRunner`, which runs `KVServer`.

### Server Startup

A server:

1. parses CLI arguments
2. creates a `KVStore`
3. configures cache mode and size
4. opens a TCP connection to ECS
5. starts an `ECServerHandler` thread for ECS messages
6. opens its own listening socket for clients and peer servers
7. spawns one thread per accepted connection

### Server Arguments

- `-p <port>`: server port, default `8080`
- `-a <address>`: bind address, default `127.0.0.1`
- `-b <ecsHost:ecsPort>`: ECS address
- `-d <directory>`: persistence directory
- `-l <file>`: log file
- `-ll <level>`: log level
- `-c <size>`: cache size
- `-s <strategy>`: cache strategy `FIFO`, `LRU`, or `LFU`
- `-h`: help

### Important Internal State in `KVStore`

Each server tracks:

- `startWrite`, `endWrite`: primary ownership interval
- `startRead`, `endRead`: effective replica/read interval metadata
- `n1`, `n2`: the next two successor servers
- `allServers`: serialized write-range metadata for clients
- `allReadRanges`: serialized read-range metadata
- `isStopped`: rejects requests while not fully initialized
- `isLocked`: rejects writes during migration/rebalancing

### One Port Handles Everything

The server listens on one socket for:

- normal client commands
- ECS-triggered inter-server transfer commands
- replica propagation commands

That means `KVClientHandler` may parse commands such as:

- client-facing: `put`, `get`, `delete`, `keyrange`, `keyrange_read`
- internal: `kvserver_transfer`, `get_all_write_range`, `put_read`, `delete_update`, `exchange_ranges_server`

This is a simple design: one TCP endpoint, command name decides the role.

## Client: What It Does

The client is a console program called `EchoClient`.

It supports:

- `connect <host> <port>`
- `disconnect`
- `send <message>`
- `logLevel <level>`
- `help`
- `quit`
- `put <key> <value>`
- `get <key>`
- `delete <key>`

### Smart Client Routing

The client is not a dumb terminal. It behaves like a metadata-aware client.

When you connect:

1. it connects to the chosen server
2. receives `Connected.`
3. immediately sends `keyrange`
4. stores the full write-range metadata in `EchoClient.serverRanges`

For each `put`, `get`, or `delete`:

1. it hashes the plain-text key locally
2. finds the responsible range in cached metadata
3. reconnects to the correct server if necessary
4. sends the command

If the server replies `server_not_responsible`, the client:

1. requests `keyrange` again
2. refreshes metadata
3. retries automatically

If the server replies `server_stopped` or `server_write_lock`, the client retries with exponential backoff and jitter for up to 10 attempts.

## Request Flow

### `put`

1. Client hashes the key and chooses the responsible server.
2. Server checks `isStopped` and `isLocked`.
3. Server hashes the key again on its side.
4. Server verifies the key is inside its write range.
5. Server stores the value in cache and possibly disk.
6. Server replies `put_success` or `put_update`.
7. If the write succeeded and replication is configured, the server asynchronously forwards `put_read` to its two successors.

### `get`

1. Client routes to the server responsible for the key's write range.
2. Server checks whether the key is in its read range.
3. If value exists in cache, it returns immediately.
4. Otherwise it tries to read from disk.
5. If disk read succeeds, it inserts the value into cache and returns it.

Because reads are allowed from read range, a server can serve:

- its own primary keys
- replica copies of its two predecessors

However, the default client does not use `keyrange_read` for routing. It always routes `get` using normal write-range metadata, so in normal usage reads still go to the primary owner. The replica-read capability exists on the server side and in the protocol, but not in the client routing strategy.

### `delete`

1. Client routes to the primary owner.
2. Server verifies write ownership.
3. Server removes the key from cache and disk.
4. Server replies `delete_success` or `delete_error`.
5. If replication is configured, it asynchronously sends `put_delete` to its two successors.

Note: the internal deletion propagation command is named `put_delete`, which is unusual naming, but that is what the code sends.

## Data Storage Model

### What Is Stored On Disk

Each server persists data in a directory chosen by `-d`.

Storage format:

- one file per key
- file name = hashed key, not the original plain key
- file content = plain value bytes

This is important:

- the original user key is not preserved as a file name
- on disk, the server stores only `MD5(key)` -> `value`

### Cache vs Disk

The cache is the first in-memory layer.

The disk write behavior is not "write-through". New or updated values are often held in cache first and written to disk when:

- the cache evicts an entry
- the server shuts down and persists the cache

So the real persistence model is:

- hot values may exist only in memory temporarily
- evicted or flushed values exist on disk

### Cache Strategies

The cache supports:

- `FIFO`
- `LFU`
- `LRU`

Implementation details:

- cache entries are stored in a `Hashtable`
- eviction order is maintained with a `PriorityQueue`
- access counters and timestamps are updated on reads

### How Updates Are Detected

The server distinguishes `put_success` from `put_update` like this:

- if key exists in cache, update is known directly
- if key is not in cache but a file already exists on disk, response is converted to `put_update`

## Replication Model

The code implements replication factor 3 when the ring has at least 3 servers:

- 1 primary copy on the owner
- 2 replica copies on the next two successors

### Write Propagation

After a successful primary `put` or `delete`, the server spawns two `PropagateChange` threads.

Each thread:

1. opens a fresh TCP connection to a successor
2. reads the successor's welcome message
3. sends `put_read` or `put_delete`
4. reads the response
5. closes the socket

This is asynchronous, fire-and-forget style replication. There is no waiting for both replicas before answering the client.

### Read Range

The server's effective read range covers:

- its own write range
- the write ranges of the previous two servers

That is why a `get` can be served by a replica holder.

### Consistency Model

This is not strongly consistent.

From the code behavior, the system is best described as eventually consistent:

- writes are accepted by the primary first
- replicas are updated asynchronously afterward
- a failure or delay during propagation can temporarily create stale replicas

## Server Addition in Detail

This is the full join path as implemented:

1. New server starts with `-b <ecsHost:ecsPort>`.
2. It opens a permanent TCP connection to ECS.
3. `ECServerHandler` sends `CONNECT <ip> <port>`.
4. ECS inserts it into `HashRing`.
5. ECS sends `ADD_SUCCESS <startWrite> <endWrite>` to the new server.
6. ECS sends `ADD_UPDATE <newStart> <newServerIp> <newServerPort>` to the old successor.
7. Old successor computes the keys that now belong to the new server.
8. Old successor connects directly to the new server.
9. Old successor sends `KVSERVER_TRANSFER`.
10. New server responds with its current write range metadata handshake.
11. Old successor sends serialized key-value objects.
12. New server stores them and sends `CONNECT_SUCCESS` back to ECS.
13. ECS updates global metadata.
14. If this is at least the third server, ECS also configures read-range replication using `ADD_UPDATE_READ` and `READ_RANGE`.

## Server Removal in Detail

For a clean shutdown:

1. Server persists cache.
2. Server sends `DELETE` to ECS.
3. ECS removes it from ring.
4. ECS tells it where to send its data with `DELETE_SUCCESS`.
5. Leaving server sends all its data to the successor via `DELETE_UPDATE`.
6. Successor stores those keys as its new primary range.
7. ECS updates ring metadata for survivors.
8. ECS adjusts replica/read-range information.

For a crash:

- ECS notices missing heartbeats
- removes the dead server
- updates metadata and replica assignments without a graceful handoff

In crash recovery, the system depends on replicas already existing on other servers.

## Important Implementation Caveats

The following points are not just design notes; they are visible in the current code and affect actual behavior.

### Replica Reads Are Implemented but Not Used by the Default Client

The server supports `keyrange_read` and can answer `get` for keys in its read range.

But `EchoClient` requests only `keyrange` on connect and routes all `get` operations using primary ownership metadata. So the shipped client does not load-balance reads across replicas.

### Delete Replication Looks Incomplete

For primary deletes, the server tries to propagate the delete to successors by sending:

`put_delete <key>`

But the command enum on the receiving side defines `DELETE_READ`, not `PUT_DELETE`.

So as written, the propagated delete command does not have a matching handler in `ServerCommand`. That means delete replication appears incomplete or broken in this branch.

### Write Locking Is Not Fully Enforced

The code intends to reject writes during rebalancing by sending `server_write_lock`.

But the helper that checks `isLocked` sends that message and then still returns control as if execution may continue. So the write-lock behavior is weaker than intended in the current implementation.

### The Pub/Sub Benchmark Is Only a Stub

`PubSubBenchmarkClient` still contains `TODO` markers for subscribe logic, notification receiving, and result processing.

So it should be read as unfinished scaffolding for milestone 5, not as working benchmark coverage of the actual code in this branch.

## Commands and Wire Protocol

### Client to Server Commands

- `put <key> <value>`
- `get <key>`
- `delete <key>`
- `keyrange`
- `keyrange_read`

### Typical Server Responses

- `put_success <key>`
- `put_update <key>`
- `put_error`
- `get_success <key> <value>`
- `get_error <key>`
- `delete_success <key> <oldValue>`
- `delete_error <key>`
- `server_not_responsible`
- `server_stopped`
- `server_write_lock`

### ECS to Server Commands

- `ADD_SUCCESS`
- `ADD_UPDATE`
- `UPDATE_OTHERS`
- `ADD_UPDATE_READ`
- `READ_RANGE`
- `DELETE_UPDATE_READ`
- `DELETE_REPLICA`
- `DELETE_SUCCESS`
- `EXCHANGE_RANGES`

### Server to Server Commands

- `KVSERVER_TRANSFER`
- `GET_ALL_WRITE_RANGE`
- `DELETE_UPDATE`
- `EXCHANGE_RANGES_SERVER`
- `put_read`
- `put_delete`

### Metadata Format

The serialized key-range metadata sent to clients looks like:

`<start>,<end>,<ip>:<port>;<start>,<end>,<ip>:<port>;...`

The client parses this into `RangeObject` instances and sorts by range end.

## Concurrency and Threading

This part matters because the project is heavily concurrent.

### ECS Concurrency

- One accept loop thread in `ECServer`
- One new `KVServerHandler` thread per connected storage server
- One scheduled heartbeat checker thread
- One `ReentrantLock` in `HashRingManager` around add/remove operations

That lock serializes topology changes so join/leave operations do not mutate the ring concurrently.

### KV Server Concurrency

- One main server thread
- One dedicated `ECServerHandler` thread for ECS communication
- One `KVClientHandler` thread per incoming TCP connection
- One scheduled heartbeat thread
- Two short-lived propagation threads per successful write when replication is active

### Data Structure Safety

- `KVStore.put`, `put_read`, and `putNotRange` are synchronized
- `KVStore.deleteNoRange` is synchronized
- `KVCache` mutating operations are synchronized

This gives coarse-grained thread safety around local state updates.

### Operational Gating

The code uses two boolean flags to coordinate topology changes:

- `isStopped`: server not yet ready to serve
- `isLocked`: temporarily reject writes during migration

Reads can still be served when appropriate unless the server is fully stopped.

## How to Run It

### Build Each Module

Examples:

```bash
cd ecs
mvn package

cd ../server
mvn package

cd ../client
mvn package
```

### Start ECS

```bash
cd ecs
java -jar target/ecs-1.0-SNAPSHOT.jar -a 0.0.0.0 -p 6000
```

### Start Servers

Example with 3 servers:

```bash
cd server
java -jar target/server-1.0-SNAPSHOT.jar -a 0.0.0.0 -p 6001 -b 127.0.0.1:6000 -d store1 -c 100 -s LRU
java -jar target/server-1.0-SNAPSHOT.jar -a 0.0.0.0 -p 6002 -b 127.0.0.1:6000 -d store2 -c 100 -s LRU
java -jar target/server-1.0-SNAPSHOT.jar -a 0.0.0.0 -p 6003 -b 127.0.0.1:6000 -d store3 -c 100 -s LRU
```

### Start Client

```bash
cd client
java -jar target/client-1.0-SNAPSHOT.jar
```

Then in the client shell:

```text
connect 127.0.0.1 6001
put name Alice
get name
delete name
disconnect
quit
```

### Docker Notes

There are Dockerfiles in `ecs/`, `server/`, and `client/`, and the repo contains example Docker commands in:

- `commands.txt`
- `server/commands.txt`
- `client/commands.txt`

## How Data Is Moved During Topology Changes

This is one of the most important design points in the project.

The ECS never transfers key-value objects itself. It only coordinates.

Actual key movement is server-to-server:

- ECS decides who should send and who should receive
- servers open direct TCP connections to each other
- data is serialized as Java objects
- sender deletes obsolete primary data after successful handoff

That keeps ECS lightweight and makes it a control-plane component rather than a data-plane component.

## What the Benchmarking Module Means

`benchmarking/src/main/java` contains:

- a harness to start ECS and multiple servers
- a `PubSubBenchmarkClient`

However, that pub/sub benchmark client is unfinished and contains `TODO` comments where subscribe, notify receive, and result collection should be.

So the benchmarking module is evidence of intended milestone 5 work, not proof that pub/sub was completed in this branch.

## What the MS5 Report Says About Pub/Sub

The report describes a notification system where clients can subscribe to key mutations and be notified on updates or deletes.

It evaluates three designs:

1. Central notification server
2. Subscription only on the write-range server
3. Subscription on any server in the key's read range

The report's conclusion is that the central notification server becomes a bottleneck, while the two distributed approaches perform much better, with write-range subscriptions slightly faster than read-range subscriptions.

But again: that design is documented in the report, not in the runtime code here.

## Practical Summary

If you need to explain this project simply:

"It is a distributed Java key-value store coordinated by an ECS node. Keys are assigned to servers using consistent hashing. Each key is stored primarily on one server and replicated to two successors. Clients are metadata-aware and route requests to the correct server. Data is cached in memory, persisted to disk as one file per hashed key, and rebalanced automatically when servers join, leave, or fail. The repository also contains milestone 5 documents about a pub/sub notification system, but that notification system is not implemented in this branch."

## Short Component Summary

- `ecs`: membership, hash ring, metadata, rebalancing coordination, heartbeat monitoring
- `server`: primary storage node, cache, persistence, replication, migration handling
- `client`: interactive CLI with metadata-aware routing and retry logic
- `benchmarking`: partial test harness, especially for planned pub/sub benchmarking
- `docs`: reports and slides from the course milestones
