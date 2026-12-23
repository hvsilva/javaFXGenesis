package vdp;

public class Vdp {

    public static final int VRAM_SIZE = 64 * 1024; // 64 KiB

    private final byte[] vram = new byte[VRAM_SIZE];

    // Latch de 2 words para a porta de controlo ($C00004 / $C00006)
    private boolean controlPendingSecondWord = false;
    private int firstControlWord = 0;

    // Endereco e codigo (CD0..CD5) configurados pelo comando de controlo
    private int addressRegister = 0; // 17 bits no hardware, mascarado para VRAM
    private int codeRegister = 0;    // 6 bits (CD5..CD0)
    private int autoIncrement = 2;   // Registrador VDP #15 (incremento padrao)

    public void reset() {
        java.util.Arrays.fill(vram, (byte) 0);
        controlPendingSecondWord = false;
        firstControlWord = 0;
        addressRegister = 0;
        codeRegister = 0;
        autoIncrement = 2;
    }

    /**
     * Escrita de 16 bits na porta de controlo ($C00004).
     */
    public void writeControlWord(int word) {
        word &= 0xFFFF;
        
        System.out.printf("[Vdp.ctrl] in word=%04X pendingBefore=%s%n", word, controlPendingSecondWord);

        if (!controlPendingSecondWord) {
            // Se os bits 15..14 forem 10 (0x8000), e uma escrita direta de registrador VDP
            if ((word & 0xC000) == 0x8000) {
                int regNum = (word >> 8) & 0x1F;
                int regVal = word & 0xFF;
                writeVdpRegister(regNum, regVal);
                return;
            }

            firstControlWord = word;
            controlPendingSecondWord = true;
            return;
        }

        // Segunda word do comando de 32 bits (endereco + codigo)
        int secondControlWord = word;
        controlPendingSecondWord = false;

        int low14 = firstControlWord & 0x3FFF;
        int high3 = secondControlWord & 0x0007;

        addressRegister = (high3 << 14) | low14;

        int cdLow2 = (firstControlWord >> 14) & 0x0003;
        int cdHigh4 = (secondControlWord >> 2) & 0x000F;

        codeRegister = (cdHigh4 << 2) | cdLow2;
        
        
        
        System.out.printf("[Vdp.writeControlWord] 1st=%04X 2nd=%04X -> addrReg=%05X codeReg=%02X autoInc=%d%n",
                firstControlWord, secondControlWord, addressRegister, codeRegister, autoIncrement);
    }

    private void writeVdpRegister(int regNum, int value) {
        if (regNum == 15) {
            autoIncrement = value & 0xFF;
        }
        // Outros registradores do VDP podem ser adicionados aqui gradualmente
    }

    /**
     * Escrita de 16 bits na porta de dados ($C00000 / $C00002).
     */
    public void writeDataWord(int word) {
        word &= 0xFFFF;
        controlPendingSecondWord = false;

        // Codigo 0b000001 (1) = escrita na VRAM
        if (codeRegister == 0x01) {
            int addr = addressRegister & (VRAM_SIZE - 1);
            vram[addr] = (byte) ((word >>> 8) & 0xFF);
            vram[(addr + 1) & (VRAM_SIZE - 1)] = (byte) (word & 0xFF);
            addressRegister = (addressRegister + autoIncrement) & 0x1FFFF;
            
            System.out.printf("[Vdp.writeDataWord] wrote %04X at VRAM[$%04X] -> nextAddr=%05X%n",
                    word, addr, addressRegister);
                   
        }
    }

    /**
     * Leitura de 16 bits na porta de dados ($C00000 / $C00002).
     */
    public int readDataWord() {
        controlPendingSecondWord = false;

        // Codigo 0b000000 (0) = leitura da VRAM
        if (codeRegister == 0x00) {
            int addr = addressRegister & (VRAM_SIZE - 1);
            int hi = vram[addr] & 0xFF;
            int lo = vram[(addr + 1) & (VRAM_SIZE - 1)] & 0xFF;
            addressRegister = (addressRegister + autoIncrement) & 0x1FFFF;
            return (hi << 8) | lo;
        }

        return 0x0000;
    }

    public int readVramByte(int address) {
        return vram[address & (VRAM_SIZE - 1)] & 0xFF;
    }

    public byte[] getVramSnapshot() {
        return java.util.Arrays.copyOf(vram, vram.length);
    }
    
    public void writePort(int address, int value) {
    	
        System.out.printf("[Vdp.writePort] addr=%06X port=%02X val=%04X%n", address, address & 0x1E, value & 0xFFFF);
        
        int port = address & 0x1E;
        
        switch (port) {

        case 0x00:
        case 0x02:
            writeDataWord(value);
            break;

        case 0x04:
        case 0x06:
            writeControlWord(value);
            break;

        default:
            System.out.printf(
                "[Vdp.writePort] Porta desconhecida: %06X%n",
                address
			);
		}

	}

    public int readPort(int address) {
    	int port = address & 0x1E;
        if (port == 0x00 || port == 0x02) {
            return readDataWord();
        } else if (port == 0x04 || port == 0x06) {
            return readStatusWord();
        }
        return 0x0000;
    }

    public int readStatusWord() {
        controlPendingSecondWord = false;
        return 0x0000; // Pode evoluir com flags de FIFO / VBlank / HBlank
    }
    
    public int getAutoIncrement() {
        return autoIncrement;
    }

    public int getAddressRegister() {
        return addressRegister;
    }

    public int getCodeRegister() {
        return codeRegister;
    }

    public boolean isControlPendingSecondWord() {
        return controlPendingSecondWord;
    }
}