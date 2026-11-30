package cpu;

import instruction.AddressingMode;
import instruction.OperandSize;
import memory.MemoryBus;

public record EffectiveAddress(
        AddressingMode mode,
        int register,
        int extensionValue
) {
    /**
     * Calcula quantos bytes extras (palavras de extensão) esse modo ocupa após o opcode.
     */
	public int extensionBytes(OperandSize size) {
        return switch (mode) {
            case DATA_REG, ADDR_REG, INDIRECT, POST_INCREMENT, PRE_DECREMENT -> 0;
            case DISPLACEMENT, INDEXED, ABS_SHORT, PC_DISPLACEMENT, PC_INDEXED -> 2;
            case ABS_LONG -> 4;
            case IMMEDIATE -> (size == OperandSize.LONG) ? 4 : 2;
        };
    }

    /**
     * Lê o valor do operando a partir do registrador ou da memória.
     */
    public int read(OperandSize size, RegisterBank regs, MemoryBus bus) {
        return switch (mode) {
            case DATA_REG -> regs.getD(register) & size.getMask();
            case ADDR_REG -> regs.getA(register) & size.getMask();
            case IMMEDIATE -> extensionValue & size.getMask();

            case INDIRECT -> readFromMemory(regs.getA(register), size, bus);
            

            case POST_INCREMENT -> {
                int addr = regs.getA(register);
                int val = readFromMemory(addr, size, bus);
                regs.setA(register, addr + stepFor(register, size));
                yield val;
            }

            case PRE_DECREMENT -> {
                int addr = regs.getA(register) - stepFor(register, size);
                regs.setA(register, addr);
                yield readFromMemory(addr, size, bus);
            }

            case DISPLACEMENT -> {
                int addr = regs.getA(register) + (short) extensionValue;
                yield readFromMemory(addr, size, bus);
            }

            case ABS_SHORT -> readFromMemory((short) extensionValue, size, bus);
            case ABS_LONG -> readFromMemory(extensionValue, size, bus);
		default -> throw new IllegalArgumentException("Unexpected value: " + mode);
        };
    }

    /**
     * Escreve o valor resultante no registrador de destino ou no endereço de memória efetivo.
     */
    public void write(int value, OperandSize size, RegisterBank regs, MemoryBus bus) {
        int masked = value & size.getMask();

        switch (mode) {
            case DATA_REG -> {
                int current = regs.getD(register);
                int updated = switch (size) {
                    case BYTE -> (current & 0xFFFF_FF00) | masked;
                    case WORD -> (current & 0xFFFF_0000) | masked;
                    case LONG -> masked;
                };
                regs.setD(register, updated);
            }
            case ADDR_REG -> {
                // MOVEA faz extensão de sinal de 16 para 32 bits quando tamanho é WORD
                int extended = (size == OperandSize.WORD) ? (short) masked : masked;
                regs.setA(register, extended);
            }
            case INDIRECT -> writeToMemory(regs.getA(register), masked, size, bus);

            case POST_INCREMENT -> {
                int addr = regs.getA(register);
                writeToMemory(addr, masked, size, bus);
                regs.setA(register, addr + stepFor(register, size));
            }

            case PRE_DECREMENT -> {
                int addr = regs.getA(register) - stepFor(register, size);
                regs.setA(register, addr);
                writeToMemory(addr, masked, size, bus);
            }

            case DISPLACEMENT -> {
                int addr = regs.getA(register) + (short) extensionValue;
                writeToMemory(addr, masked, size, bus);
            }

            case ABS_SHORT -> writeToMemory((short) extensionValue, masked, size, bus);
            case ABS_LONG -> writeToMemory(extensionValue, masked, size, bus);

            case IMMEDIATE -> throw new IllegalStateException("Não é possível escrever em modo Imediato.");
		default -> throw new IllegalArgumentException("Unexpected value: " + mode);
        }
    }

    private int stepFor(int reg, OperandSize size) {
        // No 68000, o ponteiro de pilha (A7) sempre avança/recua no mínimo 2 bytes para manter alinhamento par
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
            case ABS_LONG -> String.format("($%06x).L", extensionValue & 0x00FF_FFFF);
            case INDEXED -> String.format("$%02x(A%d,Xn)", extensionValue & 0xFF, register);
            case PC_DISPLACEMENT -> String.format("$%x(PC)", (short) extensionValue);
            case PC_INDEXED -> String.format("$%02x(PC,Xn)", extensionValue & 0xFF);
            case IMMEDIATE -> (size == OperandSize.LONG)
                    ? String.format("#$%x", extensionValue)
                    : String.format("#$%x", extensionValue & 0xFFFF);
            
        };
    }
}