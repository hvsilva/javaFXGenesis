package memory;

import vdp.Vdp; // ajuste o pacote conforme a localização do seu Vdp


public class Memory implements MemoryBus {
	
    private static final int ADDRESS_MASK = 0x00FF_FFFF; // Barramento de 24 bits (16 MB)
    private final byte[] data;
    private Vdp vdp;

    public Memory(int sizeInBytes) {
        this.data = new byte[sizeInBytes];
    }

    public void setVdp(Vdp vdp) {
        this.vdp = vdp;
    }

    public Vdp getVdp() {
        return vdp;
    }

    @Override
    public int readByte(int address) {
        int masked = address & ADDRESS_MASK;
        if (vdp != null && isVdpAddress(masked)) {
            int word = vdp.readPort(masked);
            // Em Big Endian: endereço par = byte alto, endereço ímpar = byte baixo
            return ((masked & 1) == 0) ? ((word >>> 8) & 0xFF) : (word & 0xFF);
        }
        return data[masked] & 0xFF;
    }

    @Override
    public int readWord(int address) {
        int masked = address & ADDRESS_MASK;
        if (vdp != null && isVdpAddress(masked)) {
            return vdp.readPort(masked) & 0xFFFF;
        }
        int next = (masked + 1) & ADDRESS_MASK;
        // Big Endian: byte mais significativo no endereço menor
        return ((data[masked] & 0xFF) << 8) | (data[next] & 0xFF);
    }

    @Override
    public int readLong(int address) {
        int hi = readWord(address) & 0xFFFF;
        int lo = readWord((address + 2) & ADDRESS_MASK) & 0xFFFF;
        return (hi << 16) | lo;
    }

    @Override
    public void writeByte(int address, int value) {
        int masked = address & ADDRESS_MASK;
        if (vdp != null && isVdpAddress(masked)) {
            int byteVal = value & 0xFF;
            // Se escrever byte isolado em porta de 16 bits, replica ou monta word conforme a linha
            int wordVal = ((masked & 1) == 0) ? ((byteVal << 8) | byteVal) : ((byteVal << 8) | byteVal);
            vdp.writePort(masked, wordVal);
            return;
        }
        data[masked] = (byte) (value & 0xFF);
    }

    @Override
    public void writeWord(int address, int value) {
    	
        int masked = address & ADDRESS_MASK;
        int word = value & 0xFFFF;

        if (vdp != null && isVdpAddress(masked)) {        	
            System.out.printf("[Memory.writeWord] addr=%06X port=%02X val=%04X%n",  masked, masked & 0x1E, word);                   
            vdp.writePort(masked, word);
            return;
        }

        int next = (masked + 1) & ADDRESS_MASK;
        data[masked] = (byte) ((word >>> 8) & 0xFF);
        data[next] = (byte) (word & 0xFF);
    }

    @Override
    public void writeLong(int address, int value) {
        writeWord(address, (value >>> 16) & 0xFFFF);
        writeWord((address + 2) & ADDRESS_MASK, value & 0xFFFF);
    }

    public void loadWords(int startAddress, int... words) {
        int addr = startAddress;
        for (int word : words) {
            writeWord(addr, word);
            addr += 2;
        }
    }

    public void clearRange(int startAddress, int endAddress) {
        for (int addr = startAddress; addr < endAddress; addr++) {
            writeByte(addr, 0x00);
        }
    }

    public int size() {
        return data.length;
    }

    private static boolean isVdpAddress(int address) {
        int addr = address & ADDRESS_MASK;
        return addr >= 0xC00000 && addr <= 0xC0001F;
    }
}