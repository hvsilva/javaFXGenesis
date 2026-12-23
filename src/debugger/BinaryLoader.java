package debugger;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import memory.MemoryBus;

public class BinaryLoader {

	private static final int ADDRESS_SPACE_SIZE = 0x01000000;

	public record LoadResult(int baseAddress, int entryPoint, int bytesLoaded, boolean hasVectorTable) {
	}

	public LoadResult load(Path filePath, MemoryBus memory, int defaultLoadAddress) throws IOException {

		byte[] bytes = Files.readAllBytes(filePath);

		if (bytes.length == 0) {
			throw new IllegalArgumentException("O arquivo selecionado está vazio.");
		}

		boolean hasVectors = hasValidVectorTable(bytes);

		int targetAddress = hasVectors ? 0x000000 : defaultLoadAddress;

		validateAddressRange(targetAddress, bytes.length);

		// Carrega o conteúdo binário na memória.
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

	private void validateAddressRange(int address, int length) {

		if (address < 0 || address >= ADDRESS_SPACE_SIZE) {
			throw new IllegalArgumentException("Endereço inicial inválido: " + address);
		}

		long endAddress = (long) address + length;

		if (endAddress > ADDRESS_SPACE_SIZE) {
			throw new IllegalArgumentException("O arquivo excede o espaço de endereçamento do 68000.");
		}
	}

	private boolean hasValidVectorTable(byte[] bytes) {

		if (bytes.length < 8) {
			return false;
		}

		int initialPc = ((bytes[4] & 0xFF) << 24) | ((bytes[5] & 0xFF) << 16) | ((bytes[6] & 0xFF) << 8)
				| (bytes[7] & 0xFF);

		return initialPc >= 0x000008 && (initialPc % 2 == 0) && initialPc < bytes.length;
	}
}