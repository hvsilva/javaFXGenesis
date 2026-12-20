package memory;

import vdp.Vdp;

public class Memory implements MemoryBus {

	private static final int ADDRESS_MASK = 0x00FF_FFFF;

	private final Ram ram;
	private final AddressDecoder decoder;

	private Vdp vdp;

	public Memory(int sizeInBytes) {
	    this(new Ram(sizeInBytes), null);
	}

	public Memory(Ram ram, Vdp vdp) {
	    this.ram = java.util.Objects.requireNonNull(ram);
	    this.vdp = vdp;
	    this.decoder = new AddressDecoder();
	}

	// =====================================================
	// Configuração dos dispositivos
	// =====================================================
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

		if (decoder.isVdpAddress(masked)) {
			throw new UnsupportedOperationException("Leitura de byte no VDP ainda não implementada.");
		}

		return ram.readByte(masked);
	}

	@Override
	public int readWord(int address) {

		int masked = normalizeAddress(address);

		validateAlignment(masked);

		if (decoder.isVdpAddress(masked)) {
			return requireVdp().readPort(masked) & 0xFFFF;
		}

		return ram.readWord(masked);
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

		if (decoder.isVdpAddress(masked)) {
			throw new UnsupportedOperationException("Escrita de byte no VDP ainda não implementada.");
		}

		ram.writeByte(masked, value);
	}

	@Override
	public void writeWord(int address, int value) {

		int masked = normalizeAddress(address);

		validateAlignment(masked);

		if (decoder.isVdpAddress(masked)) {
			requireVdp().writePort(masked, value);
			return;
		}

		ram.writeWord(masked, value);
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

	public void clearRange(int startAddress, int endAddress) {
		ram.clearRange(startAddress, endAddress);
	}

	public int size() {
		return ram.size();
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

	private Vdp requireVdp() {
		if (vdp == null) {
			throw new IllegalStateException("VDP não foi conectado à memória.");
		}
		return vdp;
	}
}