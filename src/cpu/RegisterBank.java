package cpu;

public class RegisterBank {
    private final int[] d = new int[8]; // D0 - D7
    private final int[] a = new int[7]; // A0 - A6
    private int usp;                    // User Stack Pointer (A7 em modo usuário)
    private int ssp;                    // Supervisor Stack Pointer (A7 em modo supervisor)
    private int pc;                     // Program Counter
    private final StatusRegister sr;

    public RegisterBank(StatusRegister sr) {
        this.sr = sr;
    }

    public int getD(int reg) {
        return d[reg & 7];
    }

    public void setD(int reg, int value) {
        d[reg & 7] = value;
    }

    public int getA(int reg) {
        int index = reg & 7;
        if (index == 7) {
            return sr.isSupervisor() ? ssp : usp;
        }
        return a[index];
    }

    public void setA(int reg, int value) {
        int index = reg & 7;
        if (index == 7) {
            if (sr.isSupervisor()) {
                ssp = value;
            } else {
                usp = value;
            }
        } else {
            a[index] = value;
        }
    }

    public int getPC() {
        return pc;
    }

    public void setPC(int pc) {
        this.pc = pc & 0x00FF_FFFF;
    }

    public void advancePC(int bytes) {
        this.pc = (this.pc + bytes) & 0x00FF_FFFF;
    }

    public int getUSP() {
        return usp;
    }

    public void setUSP(int usp) {
        this.usp = usp;
    }

    public int getSSP() {
        return ssp;
    }

    public void setSSP(int ssp) {
        this.ssp = ssp;
    }

    public StatusRegister getSR() {
        return sr;
    }
}