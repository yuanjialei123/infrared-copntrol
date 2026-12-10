package com.irremotelab.app.infrared;

public class EncodingRequest {
    public String protocol = "NEC";
    public int frequency = 38000;
    public String hexData = "";
    public String rawData = "";
    public String address = "";
    public String command = "";
    public int bitCount = 0;
    public boolean lsbFirst = true;
    public NecTiming timing = NecTiming.defaults();
    public int repeatCount = 0;
    public int repeatIntervalUs = 0;

    public static EncodingRequest nec(String address, String command) {
        EncodingRequest request = new EncodingRequest();
        request.protocol = "NEC";
        request.address = address;
        request.command = command;
        request.hexData = "";
        return request;
    }

    public static EncodingRequest raw(int[] pattern, int frequency) {
        EncodingRequest request = new EncodingRequest();
        request.protocol = "RAW";
        request.frequency = frequency;
        request.rawData = RawUtils.formatRaw(pattern);
        return request;
    }
}
