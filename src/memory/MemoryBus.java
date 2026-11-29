package memory;

public interface MemoryBus {
    int readByte(int address);
    int readWord(int address);
    int readLong(int address);

    void writeByte(int address, int value);
    void writeWord(int address, int value);
    void writeLong(int address, int value);
}