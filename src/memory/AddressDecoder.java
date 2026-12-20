package memory;

public final class AddressDecoder {

    public static final int VDP_START = 0xC00000;
    public static final int VDP_END   = 0xC0001F;

    public boolean isVdpAddress(int address) {
        int masked = address & 0x00FF_FFFF;
        return masked >= VDP_START && masked <= VDP_END;               
    }
}