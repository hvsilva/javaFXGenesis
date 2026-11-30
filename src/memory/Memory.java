package memory;

public class Memory implements MemoryBus {
    private static final int ADDRESS_MASK = 0x00FF_FFFF; // Barramento de 24 bits (16 MB)
    private final byte[] data;

    public Memory(int sizeInBytes) {
        this.data = new byte[sizeInBytes];
    }

    @Override
    public int readByte(int address) {
        int masked = address & ADDRESS_MASK;
        return data[masked] & 0xFF;
    }

    @Override
    public int readWord(int address) {
        int masked = address & ADDRESS_MASK;
        // Big Endian: byte mais significativo no endereço menor
        return ((data[masked] & 0xFF) << 8) | (data[masked + 1] & 0xFF);
    }

    @Override
    public int readLong(int address) {
        return (readWord(address) << 16) | readWord(address + 2);
    }

    @Override
    public void writeByte(int address, int value) {
        int masked = address & ADDRESS_MASK;
        data[masked] = (byte) (value & 0xFF);
    }

    @Override
    public void writeWord(int address, int value) {
        int masked = address & ADDRESS_MASK;
        data[masked] = (byte) ((value >>> 8) & 0xFF);
        data[masked + 1] = (byte) (value & 0xFF);
    }

    @Override
    public void writeLong(int address, int value) {
        writeWord(address, (value >>> 16) & 0xFFFF);
        writeWord(address + 2, value & 0xFFFF);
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
}