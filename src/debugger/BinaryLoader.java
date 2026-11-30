package debugger;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import memory.Memory;

public class BinaryLoader {

    public record LoadResult(int baseAddress, int entryPoint, int bytesLoaded, boolean hasVectorTable) {}

    public LoadResult load(Path filePath, Memory memory, int defaultLoadAddress) throws IOException {
        byte[] bytes = Files.readAllBytes(filePath);
        if (bytes.length == 0) {
            throw new IllegalArgumentException("O arquivo selecionado está vazio.");
        }

        boolean hasVectors = hasValidVectorTable(bytes);
        int targetAddress = hasVectors ? 0x000000 : defaultLoadAddress;

        if (targetAddress + bytes.length > memory.size()) {
            throw new IllegalArgumentException(String.format(
                    "Arquivo (%d bytes) excede a capacidade da memória (%d bytes).",
                    bytes.length, memory.size()
            ));
        }

        // Limpa toda a memória antes de carregar o novo binário
        memory.clearRange(0x000000, memory.size());

        for (int i = 0; i < bytes.length; i++) {
            memory.writeByte(targetAddress + i, bytes[i] & 0xFF);
        }

        int entryPoint;
        if (hasVectors) {
            entryPoint = memory.readLong(0x000004) & 0x00FF_FFFF;
        } else {
            memory.writeLong(0x000000, 0x0000FF00);
            memory.writeLong(0x000004, defaultLoadAddress);
            entryPoint = defaultLoadAddress;
        }

        return new LoadResult(targetAddress, entryPoint, bytes.length, hasVectors);
    }

    private boolean hasValidVectorTable(byte[] bytes) {
        if (bytes.length < 8) {
            return false;
        }
        int initialPc = ((bytes[4] & 0xFF) << 24)
                | ((bytes[5] & 0xFF) << 16)
                | ((bytes[6] & 0xFF) << 8)
                | (bytes[7] & 0xFF);

        // No 68000, o PC inicial deve ser par, diferente de zero e apontar dentro da faixa do arquivo
        return initialPc >= 0x000008 && (initialPc % 2 == 0) && initialPc < bytes.length;
    }
}