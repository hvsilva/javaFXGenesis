
package cpu;

import assembler.AddressingMode;
import assembler.OperandSize;
import memory.MemoryBus;

public record EffectiveAddress(AddressingMode mode, int register, int extensionValue, int extensionAddress) {

	// Mantém compatibilidade com os construtores existentes.
	public EffectiveAddress(AddressingMode mode, int register, int extensionValue) {
		this(mode, register, extensionValue, 0);
	}

	/**
	 * Calcula quantos bytes extras o modo de endereçamento ocupa.
	 */
	public int extensionBytes(OperandSize size) {
		return switch (mode) {
		case DATA_REG, ADDR_REG, INDIRECT, POST_INCREMENT, PRE_DECREMENT -> 0;
		case DISPLACEMENT, INDEXED, ABS_SHORT, PC_DISPLACEMENT, PC_INDEXED -> 2;
		case ABS_LONG -> 4;
		case IMMEDIATE -> size == OperandSize.LONG ? 4 : 2;
		};
	}

	/**
	 * Calcula o endereço efetivo.
	 */
	public int calculateAddress(RegisterBank regs) {
		return switch (mode) {
		case INDIRECT, POST_INCREMENT -> regs.getA(register);
		case PRE_DECREMENT -> regs.getA(register);
		case DISPLACEMENT -> regs.getA(register) + (short) extensionValue;
		case INDEXED -> regs.getA(register) + calculateIndex(regs);
		case ABS_SHORT -> (short) extensionValue;
		case ABS_LONG -> extensionValue;
		case PC_DISPLACEMENT -> extensionAddress + (short) extensionValue;
		case PC_INDEXED -> extensionAddress + calculateIndex(regs);
		default -> throw new UnsupportedOperationException("Modo sem endereço efetivo: " + mode);
		};
	}

	/**
	 * Calcula o valor do registrador de índice.
	 */
	private int calculateIndex(RegisterBank regs) {
		boolean addressRegister = (extensionValue & 0x8000) != 0;
		int registerNumber = (extensionValue >>> 12) & 0x7;
		boolean longIndex = (extensionValue & 0x0800) != 0;

		int indexValue = addressRegister ? regs.getA(registerNumber) : regs.getD(registerNumber);

		if (!longIndex) {
			indexValue = (short) indexValue;
		}

		int displacement = (byte) extensionValue;

		return indexValue + displacement;
	}

	/**
	 * Lê o operando.
	 */
	public int read(OperandSize size, RegisterBank regs, MemoryBus bus) {
		return switch (mode) {
		case DATA_REG -> regs.getD(register) & size.getMask();
		case ADDR_REG -> regs.getA(register) & size.getMask();
		case IMMEDIATE -> extensionValue & size.getMask();
		case INDIRECT -> readFromMemory(calculateAddress(regs), size, bus);
		case POST_INCREMENT -> {
			int address = regs.getA(register);
			int value = readFromMemory(address, size, bus);
			regs.setA(register, address + stepFor(register, size));
			yield value;
		}

		case PRE_DECREMENT -> {
			int address = regs.getA(register) - stepFor(register, size);
			regs.setA(register, address);
			yield readFromMemory(address, size, bus);
		}

		case DISPLACEMENT, INDEXED, ABS_SHORT, ABS_LONG, PC_DISPLACEMENT, PC_INDEXED ->
			readFromMemory(calculateAddress(regs), size, bus);
		};
	}

	/**
	 * Escreve o resultado no destino.
	 */
	public void write(int value, OperandSize size, RegisterBank regs, MemoryBus bus) {
		int masked = value & size.getMask();

		switch (mode) {
		case DATA_REG -> {
			int current = regs.getD(register);

			int updated = switch (size) {
			case BYTE -> (current & 0xFFFFFF00) | masked;
			case WORD -> (current & 0xFFFF0000) | masked;
			case LONG -> masked;
			};

			regs.setD(register, updated);
		}

		case ADDR_REG -> {
			int extended = size == OperandSize.WORD ? (short) masked : masked;
			regs.setA(register, extended);
		}

		case INDIRECT -> writeToMemory(calculateAddress(regs), masked, size, bus);

		case POST_INCREMENT -> {
			int address = regs.getA(register);
			writeToMemory(address, masked, size, bus);
			regs.setA(register, address + stepFor(register, size));
		}

		case PRE_DECREMENT -> {
			int address = regs.getA(register) - stepFor(register, size);
			regs.setA(register, address);
			writeToMemory(address, masked, size, bus);
		}

		case DISPLACEMENT, INDEXED, ABS_SHORT, ABS_LONG -> writeToMemory(calculateAddress(regs), masked, size, bus);

		case PC_DISPLACEMENT, PC_INDEXED ->
			throw new IllegalStateException("Endereçamento relativo ao PC não pode ser destino.");

		case IMMEDIATE -> throw new IllegalStateException("Não é possível escrever em modo imediato.");
		}
	}

	private int stepFor(int reg, OperandSize size) {
		if (reg == 7 && size == OperandSize.BYTE) {
			return 2;
		}

		return size.getBytes();
	}

	private int readFromMemory(int address, OperandSize size, MemoryBus bus) {
		return switch (size) {
		case BYTE -> bus.readByte(address);
		case WORD -> bus.readWord(address);
		case LONG -> bus.readLong(address);
		};
	}

	private void writeToMemory(int address, int value, OperandSize size, MemoryBus bus) {
		switch (size) {
		case BYTE -> bus.writeByte(address, value);
		case WORD -> bus.writeWord(address, value);
		case LONG -> bus.writeLong(address, value);
		}
	}

	public String toAssembly(OperandSize size) {
		return switch (mode) {
		case DATA_REG -> "D" + register;
		case ADDR_REG -> "A" + register;
		case INDIRECT -> "(A" + register + ")";
		case POST_INCREMENT -> "(A" + register + ")+";
		case PRE_DECREMENT -> "-(A" + register + ")";

		case DISPLACEMENT -> String.format("$%x(A%d)", (short) extensionValue, register);
		case ABS_SHORT -> String.format("($%04x).W", extensionValue & 0xFFFF);
		case ABS_LONG -> String.format("($%06x).L", extensionValue & 0x00FFFFFF);
		case INDEXED -> String.format("$%02x(A%d,Xn)", extensionValue & 0xFF, register);
		case PC_DISPLACEMENT -> String.format("$%x(PC)", (short) extensionValue);
		case PC_INDEXED -> String.format("$%02x(PC,Xn)", extensionValue & 0xFF);
		case IMMEDIATE -> size == OperandSize.LONG ? String.format("#$%x", extensionValue)
				: String.format("#$%x", extensionValue & 0xFFFF);
		};
	}
}
