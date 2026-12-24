
package memory;

public final class AddressDecoder {

    // ROM do cartucho
    public static final int ROM_START = 0x000000;

    // RAM principal: 64 KiB
    public static final int RAM_START = 0xFF0000;
    public static final int RAM_END = 0xFFFFFF;

    // Portas do VDP
    public static final int VDP_START = 0xC00000;
    public static final int VDP_END = 0xC0001F;

    private static final int ADDRESS_MASK = 0x00FF_FFFF;

    public boolean isRomAddress(int address, int romSize) {

        int masked = address & ADDRESS_MASK;

        return masked >= ROM_START
                && masked < ROM_START + romSize;
    }

    public boolean isRamAddress(int address) {

        int masked = address & ADDRESS_MASK;

        return masked >= RAM_START
                && masked <= RAM_END;
    }

    public boolean isVdpAddress(int address) {

        int masked = address & ADDRESS_MASK;

        return masked >= VDP_START
                && masked <= VDP_END;
    }
}
