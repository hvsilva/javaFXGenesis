package memory;

import java.util.Arrays;

public final class Ram {

    private final byte[] data;

    public Ram(int sizeInBytes) {
        if (sizeInBytes <= 0) {
            throw new IllegalArgumentException(
                    "O tamanho da RAM deve ser maior que zero."
            );
        }

        this.data = new byte[sizeInBytes];
    }

    public int readByte(int address) {
        return data[address] & 0xFF;
    }

    public int readWord(int address) {
        int high = readByte(address);
        int low = readByte(address + 1);

        return (high << 8) | low;
    }

    public int readLong(int address) {
        int high = readWord(address);
        int low = readWord(address + 2);

        return (high << 16) | low;
    }

    public void writeByte(int address, int value) {
        data[address] = (byte) value;
    }

    public void writeWord(int address, int value) {
        writeByte(address, value >>> 8);
        writeByte(address + 1, value);
    }

    public void writeLong(int address, int value) {
        writeWord(address, value >>> 16);
        writeWord(address + 2, value);
    }

    public void clearRange(int startAddress, int endAddress) {
        Arrays.fill(data, startAddress, endAddress, (byte) 0);
    }

    public int size() {
        return data.length;
    }
}