
package memory;

import java.util.Objects;

import vdp.Vdp;

public class MemoryController implements MemoryBus {

	private static final int ADDRESS_MASK = 0x00FF_FFFF;

	private final Ram ram;
	private final AddressDecoder decoder;

	private Rom rom;
	private Vdp vdp;

	public MemoryController(int sizeInBytes) {
		this(new Ram(sizeInBytes), null, null);
	}

	public MemoryController(Ram ram, Vdp vdp) {
		this(ram, null, vdp);
	}

	public MemoryController(Ram ram, Rom rom, Vdp vdp) {

		this.ram = Objects.requireNonNull(ram);
		this.rom = rom;
		this.vdp = vdp;

		this.decoder = new AddressDecoder();
	}

	// =====================================================
	// Configuração dos dispositivos
	// =====================================================

	public void setRom(Rom rom) {
		this.rom = Objects.requireNonNull(rom);
	}

	public Rom getRom() {
		return rom;
	}

	public void setVdp(Vdp vdp) {
		this.vdp = vdp;
	}

	public Vdp getVdp() {
		return vdp;
	}

	// =====================================================
	// Leitura
	// =====================================================

	@Override
	public int readByte(int address) {

		int masked = normalizeAddress(address);

		if (isRomAddress(masked)) {
			return requireRom().readByte(masked);
		}

		if (decoder.isVdpAddress(masked)) {
			throw new UnsupportedOperationException("Leitura de byte no VDP ainda não implementada.");
		}

		if (decoder.isRamAddress(masked)) {
			return ram.readByte(translateRamAddress(masked));
		}

		throw unmappedAddress(masked);
	}

	@Override
	public int readWord(int address) {

		int masked = normalizeAddress(address);
		validateAlignment(masked);

		if (isRomAddress(masked)) {
			return requireRom().readWord(masked);
		}

		if (decoder.isVdpAddress(masked)) {
			return requireVdp().readPort(masked) & 0xFFFF;
		}

		if (decoder.isRamAddress(masked)) {
			return ram.readWord(translateRamAddress(masked));
		}

		throw unmappedAddress(masked);
	}

	@Override
	public int readLong(int address) {

		int masked = normalizeAddress(address);
		validateAlignment(masked);

		int high = readWord(masked);
		int low = readWord(normalizeAddress(masked + 2));

		return (high << 16) | low;
	}

	// =====================================================
	// Escrita
	// =====================================================

	@Override
	public void writeByte(int address, int value) {

		int masked = normalizeAddress(address);

		if (isRomAddress(masked)) {
			throw new UnsupportedOperationException("Não é permitido escrever diretamente na ROM.");
		}

		if (decoder.isVdpAddress(masked)) {
			throw new UnsupportedOperationException("Escrita de byte no VDP ainda não implementada.");
		}

		if (decoder.isRamAddress(masked)) {
			ram.writeByte(translateRamAddress(masked), value);
			return;
		}

		throw unmappedAddress(masked);
	}

	@Override
	public void writeWord(int address, int value) {

		int masked = normalizeAddress(address);
		validateAlignment(masked);

		if (isRomAddress(masked)) {
			throw new UnsupportedOperationException("Não é permitido escrever diretamente na ROM.");
		}

		if (decoder.isVdpAddress(masked)) {
			requireVdp().writePort(masked, value);
			return;
		}

		if (decoder.isRamAddress(masked)) {
			ram.writeWord(translateRamAddress(masked), value);
			return;
		}

		throw unmappedAddress(masked);
	}

	@Override
	public void writeLong(int address, int value) {

		int masked = normalizeAddress(address);
		validateAlignment(masked);

		writeWord(masked, value >>> 16);
		writeWord(normalizeAddress(masked + 2), value);
	}

	// =====================================================
	// Operações auxiliares
	// =====================================================

	public void loadWords(int startAddress, int... words) {

		int address = normalizeAddress(startAddress);

		for (int word : words) {
			writeWord(address, word);
			address = normalizeAddress(address + 2);
		}
	}

	/**
	 * Limpa um intervalo da RAM utilizando endereços absolutos.
	 *
	 * Converte os endereços absolutos do barramento em índices relativos à memória
	 * RAM física.
	 *
	 * O endereço final é exclusivo.
	 */
	public void clearRange(int startAddress, int endAddress) {

		int ramEndExclusive = AddressDecoder.RAM_END + 1;

		if (startAddress < AddressDecoder.RAM_START || endAddress > ramEndExclusive || startAddress >= endAddress) {

			throw new IllegalArgumentException("Intervalo inválido para limpeza da RAM.");
		}

		// Converte endereços absolutos em índices relativos à RAM.
		int startOffset = startAddress - AddressDecoder.RAM_START;
		int endOffset = endAddress - AddressDecoder.RAM_START;

		// Limpa o intervalo na memória física.
		ram.clearRange(startOffset, endOffset);
	}

	public int size() {
		return ram.size();
	}

	// =====================================================
	// Tradução e identificação
	// =====================================================

	private boolean isRomAddress(int address) {

		return rom != null && decoder.isRomAddress(address, rom.size());
	}

	private int translateRamAddress(int address) {
		return address - AddressDecoder.RAM_START;
	}

	// =====================================================
	// Validações
	// =====================================================

	private int normalizeAddress(int address) {
		return address & ADDRESS_MASK;
	}

	private void validateAlignment(int address) {

		if ((address & 1) != 0) {
			throw new AddressErrorException(address);
		}
	}

	private Rom requireRom() {

		if (rom == null) {
			throw new IllegalStateException("ROM não foi conectada à memória.");
		}

		return rom;
	}

	private Vdp requireVdp() {

		if (vdp == null) {
			throw new IllegalStateException("VDP não foi conectado à memória.");
		}

		return vdp;
	}

	private IllegalArgumentException unmappedAddress(int address) {

		return new IllegalArgumentException(String.format("Endereço sem dispositivo mapeado: $%06X", address));
	}
}
