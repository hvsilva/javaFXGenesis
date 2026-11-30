package cpu;

public class StatusRegister {
    // Bits de condição (CCR - bits 0..4)
    public static final int FLAG_C = 0x0001; // Carry
    public static final int FLAG_V = 0x0002; // Overflow
    public static final int FLAG_Z = 0x0004; // Zero
    public static final int FLAG_N = 0x0008; // Negative
    public static final int FLAG_X = 0x0010; // Extend

    // Bits de sistema (bits 8..15)
    public static final int FLAG_S = 0x2000; // Supervisor mode
    public static final int FLAG_T = 0x8000; // Trace mode

    private int value;

    public StatusRegister() {
        // Inicia em modo Supervisor com interrupções mascaradas ($2700)
        this.value = 0x2700;
    }

    public int getValue() {
        return value & 0xFFFF;
    }

    public void setValue(int newValue) {
        this.value = newValue & 0xFFFF;
    }

    public boolean isFlagSet(int flagMask) {
        return (value & flagMask) != 0;
    }

    public void setFlag(int flagMask, boolean enabled) {
        if (enabled) {
            value |= flagMask;
        } else {
            value &= ~flagMask;
        }
    }

    public boolean isSupervisor() {
        return isFlagSet(FLAG_S);
    }

    public void updateLogicFlags32(int result) {
        setFlag(FLAG_N, result < 0);
        setFlag(FLAG_Z, result == 0);
        setFlag(FLAG_V, false);
        setFlag(FLAG_C, false);
    }

    public void updateAddFlags32(int src, int dst, int result) {
        boolean sm = src < 0;
        boolean dm = dst < 0;
        boolean rm = result < 0;

        boolean carry = (sm && dm) || (!rm && (sm || dm));
        boolean overflow = (sm && dm && !rm) || (!sm && !dm && rm);

        setFlag(FLAG_N, rm);
        setFlag(FLAG_Z, result == 0);
        setFlag(FLAG_V, overflow);
        setFlag(FLAG_C, carry);
        setFlag(FLAG_X, carry);
    }

    public void updateSubFlags32(int src, int dst, int result) {
        boolean sm = src < 0;
        boolean dm = dst < 0;
        boolean rm = result < 0;

        boolean borrow = (sm && !dm) || (rm && (!dm || sm));
        boolean overflow = (!sm && dm && !rm) || (sm && !dm && rm);

        setFlag(FLAG_N, rm);
        setFlag(FLAG_Z, result == 0);
        setFlag(FLAG_V, overflow);
        setFlag(FLAG_C, borrow);
        setFlag(FLAG_X, borrow);
    }
    
    public void updateLogicFlags(int result, instruction.OperandSize size) {
        int masked = result & size.getMask();
        setFlag(FLAG_N, (masked & size.getSignBit()) != 0);
        setFlag(FLAG_Z, masked == 0);
        setFlag(FLAG_V, false);
        setFlag(FLAG_C, false);
    }
}