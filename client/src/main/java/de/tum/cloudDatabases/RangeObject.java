package de.tum.cloudDatabases;

public class RangeObject implements Comparable<RangeObject> {
    private final String rangeStart;
    private final String rangeEnd;
    private final String ipAddress;
    private final String port;

    public String getRangeEnd() {
        return rangeEnd;
    }

    public String getIpAddress() {
        return ipAddress;
    }

    public String getPort() {
        return port;
    }

    public String getRangeStart() {
        return rangeStart;
    }

    public RangeObject(String rangeStart, String rangeEnd, String ipAddress, String port) {
        this.rangeStart = rangeStart;
        this.rangeEnd = rangeEnd;
        this.ipAddress = ipAddress;
        this.port = port;
    }

    @Override
    public int compareTo(RangeObject o) {
        return rangeEnd.compareTo(o.rangeEnd);
    }
}
