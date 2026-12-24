
package memory;

import java.util.Objects;

public final class Rom {

    private final byte[] data;

    public Rom(byte[] image) {

        Objects.requireNonNull(image, "A imagem da ROM não pode ser nula.");

        if (image.length == 0) {
            throw new IllegalArgumentException(
                    "A imagem da ROM não pode estar vazia."
            );
        }

        // Mantém uma cópia independente da imagem original.
        this.data = image.clone();
    }

    // =====================================================
    // Leitura
    // =====================================================

    public int readByte(int address) {

        validateAddress(address, 1);

        return data[address] & 0xFF;
    }

    public int readWord(int address) {

        validateAddress(address, 2);

        int high = readByte(address);
        int low = readByte(address + 1);

        return (high << 8) | low;
    }

    public int readLong(int address) {

        validateAddress(address, 4);

        int high = readWord(address);
        int low = readWord(address + 2);

        return (high << 16) | low;
    }

    // =====================================================
    // Informações
    // =====================================================

    public int size() {
        return data.length;
    }

    // =====================================================
    // Validação
    // =====================================================

    private void validateAddress(int address, int length) {

        if (address < 0 || address > data.length - length) {

            throw new IndexOutOfBoundsException(
                    String.format(
                            "Endereço fora da ROM: $%06X (tamanho: %d bytes)",
                            address,
                            data.length
                    )
            );
        }
    }
}
