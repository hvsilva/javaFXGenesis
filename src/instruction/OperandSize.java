package instruction;

public enum OperandSize {
    BYTE(1, 0xFF, 0x80),
    WORD(2, 0xFFFF, 0x8000),
    LONG(4, 0xFFFF_FFFF, 0x8000_0000);

    private final int bytes;
    private final int mask;
    private final int signBit;

    OperandSize(int bytes, int mask, int signBit) {
        this.bytes = bytes;
        this.mask = mask;
        this.signBit = signBit;
    }

    public int getBytes() {
        return bytes;
    }

    public int getMask() {
        return mask;
    }

    public int getSignBit() {
        return signBit;
    }
}