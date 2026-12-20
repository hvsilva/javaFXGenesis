package memory;

public class AddressErrorException extends RuntimeException {

	private static final long serialVersionUID = 1L;

	private final int address;

	public AddressErrorException(int address) {
		super(String.format("Address Error: acesso desalinhado no endereço $%06X", address & 0x00FF_FFFF));
		this.address = address & 0x00FF_FFFF;
	}

	public int getAddress() {
		return address;
	}
}