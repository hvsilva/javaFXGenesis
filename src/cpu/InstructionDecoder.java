package cpu;

import assembler.AddressingMode;
import assembler.Instruction;
import assembler.InstructionType;
import assembler.OperandSize;
import memory.MemoryBus;

public class InstructionDecoder {

    public Instruction decode(int pc, MemoryBus bus) {
        int opcode = bus.readWord(pc);

        // NOP -> $4E71
        if (opcode == 0x4E71) {
            return new Instruction(InstructionType.NOP, OperandSize.WORD, opcode, null, null, 0, 2);
        }

        // STOP #$xxxx -> $4E72
        if (opcode == 0x4E72) {
            int immediateSr = bus.readWord(pc + 2);
            return new Instruction(InstructionType.STOP, OperandSize.WORD, opcode, null, null, immediateSr, 4);
        }

        // MOVEQ #<data8>, Dn -> 0111 rrr0 dddddddd
        if ((opcode & 0xF100) == 0x7000) {
            int destReg = (opcode >>> 9) & 0x7;
            int data8 = (byte) (opcode & 0xFF);
            EffectiveAddress dst = new EffectiveAddress(AddressingMode.DATA_REG, destReg, 0);
            return new Instruction(InstructionType.MOVEQ, OperandSize.LONG, opcode, null, dst, data8, 2);
        }

        // ADD.L Dm, Dn -> 1101 rrr0 1000 0mmm
        if ((opcode & 0xF1F8) == 0xD080) {
            int destReg = (opcode >>> 9) & 0x7;
            int srcReg = opcode & 0x7;
            return new Instruction(
                    InstructionType.ADD_L_DN_TO_DN,
                    OperandSize.LONG,
                    opcode,
                    new EffectiveAddress(AddressingMode.DATA_REG, srcReg, 0),
                    new EffectiveAddress(AddressingMode.DATA_REG, destReg, 0),
                    0,
                    2
            );
        }

        // SUB.L Dm, Dn -> 1001 rrr0 1000 0mmm
        if ((opcode & 0xF1F8) == 0x9080) {
            int destReg = (opcode >>> 9) & 0x7;
            int srcReg = opcode & 0x7;
            return new Instruction(
                    InstructionType.SUB_L_DN_TO_DN,
                    OperandSize.LONG,
                    opcode,
                    new EffectiveAddress(AddressingMode.DATA_REG, srcReg, 0),
                    new EffectiveAddress(AddressingMode.DATA_REG, destReg, 0),
                    0,
                    2
            );
        }

       // MOVE / MOVEA -> bits 15..14 = 00, tamanho em bits 13..12 (01=Byte, 11=Word, 10=Long)
        int topTwoBits = (opcode >>> 14) & 0x3;
        int sizeBits = (opcode >>> 12) & 0x3;
        if (topTwoBits == 0 && sizeBits != 0) {
            try {
                OperandSize size = switch (sizeBits) {
                    case 0b01 -> OperandSize.BYTE;
                    case 0b11 -> OperandSize.WORD;
                    case 0b10 -> OperandSize.LONG;
                    default -> throw new IllegalStateException();
                };

                int cursor = pc + 2;

                int srcMode = (opcode >>> 3) & 0x7;
                int srcReg = opcode & 0x7;
                EffectiveAddress src = decodeEffectiveAddress(srcMode, srcReg, size, cursor, bus);
                cursor += src.extensionBytes(size);

                int dstReg = (opcode >>> 9) & 0x7;
                int dstMode = (opcode >>> 6) & 0x7;

                // No hardware 68000, destino de MOVE não pode ser Imediato (111/100) nem relativo a PC (111/010, 111/011)
                if (dstMode == 0b111 && dstReg > 0b001) {
                    return new Instruction(InstructionType.ILLEGAL, OperandSize.WORD, opcode, null, null, 0, 2);
                }

                EffectiveAddress dst = decodeEffectiveAddress(dstMode, dstReg, size, cursor, bus);
                cursor += dst.extensionBytes(size);

                InstructionType type = (dst.mode() == AddressingMode.ADDR_REG)
                        ? InstructionType.MOVEA
                        : InstructionType.MOVE;

                return new Instruction(type, size, opcode, src, dst, 0, cursor - pc);
            } catch (UnsupportedOperationException ex) {
                return new Instruction(InstructionType.ILLEGAL, OperandSize.WORD, opcode, null, null, 0, 2);
            }
        }
        
        // LEA <ea>, An -> 0100 rrr 111 mmm rrr (sempre tamanho LONG / 32 bits)
        if ((opcode & 0xF1C0) == 0x41C0) {
            int destReg = (opcode >>> 9) & 0x7; // A0..A7
            int srcMode = (opcode >>> 3) & 0x7;
            int srcReg = opcode & 0x7;

            // Modos válidos de <ea> para LEA no 68000:
            // INDIRECT (010), DISPLACEMENT (101), INDEXED (110),
            // ABS_SHORT (111/000), ABS_LONG (111/001), PC_DISPLACEMENT (111/010), PC_INDEXED (111/011)
            boolean validEa = switch (srcMode) {
                case 0b010, 0b101, 0b110 -> true;
                case 0b111 -> srcReg <= 0b011;
                default -> false;
            };

            if (!validEa) {
                return new Instruction(InstructionType.ILLEGAL, OperandSize.LONG, opcode, null, null, 0, 2);
            }

            try {
                EffectiveAddress src = decodeEffectiveAddress(srcMode, srcReg, OperandSize.LONG, pc + 2, bus);
                EffectiveAddress dst = new EffectiveAddress(AddressingMode.ADDR_REG, destReg, 0);
                int totalBytes = 2 + src.extensionBytes(OperandSize.LONG);

                return new Instruction(
                        InstructionType.LEA,
                        OperandSize.LONG,
                        opcode,
                        src,
                        dst,
                        0,
                        totalBytes
                );
            } catch (UnsupportedOperationException ex) {
                return new Instruction(InstructionType.ILLEGAL, OperandSize.LONG, opcode, null, null, 0, 2);
            }
        }
        
       // DBF Dn, label -> 0101 1100 1000 1rrr ($50C8..$50CF) + disp16 (4 bytes)
        if ((opcode & 0xFFF8) == 0x50C8) {
            int dataReg = opcode & 0x7;
            short disp16 = (short) bus.readWord(pc + 2);
            EffectiveAddress dst = new EffectiveAddress(AddressingMode.DATA_REG, dataReg, 0);
            return new Instruction(
                    InstructionType.DBF,
                    OperandSize.WORD,
                    opcode,
                    null,
                    dst,
                    disp16,
                    4
            );
        }

        return new Instruction(InstructionType.ILLEGAL, OperandSize.WORD, opcode, null, null, 0, 2);
    }

    private EffectiveAddress decodeEffectiveAddress(int mode, int reg, OperandSize size, int extAddr, MemoryBus bus) {
        return switch (mode) {
            case 0b000 -> new EffectiveAddress(AddressingMode.DATA_REG, reg, 0);
            case 0b001 -> new EffectiveAddress(AddressingMode.ADDR_REG, reg, 0);
            case 0b010 -> new EffectiveAddress(AddressingMode.INDIRECT, reg, 0);
            case 0b011 -> new EffectiveAddress(AddressingMode.POST_INCREMENT, reg, 0);
            case 0b100 -> new EffectiveAddress(AddressingMode.PRE_DECREMENT, reg, 0);
            case 0b101 -> new EffectiveAddress(AddressingMode.DISPLACEMENT, reg, bus.readWord(extAddr));
            case 0b110 -> new EffectiveAddress(AddressingMode.INDEXED, reg, bus.readWord(extAddr));
            case 0b111 -> switch (reg) {
                case 0b000 -> new EffectiveAddress(AddressingMode.ABS_SHORT, 0, bus.readWord(extAddr));
                case 0b001 -> new EffectiveAddress(AddressingMode.ABS_LONG, 0, bus.readLong(extAddr));
                case 0b010 -> new EffectiveAddress(AddressingMode.PC_DISPLACEMENT, 0, bus.readWord(extAddr));
                case 0b011 -> new EffectiveAddress(AddressingMode.PC_INDEXED, 0, bus.readWord(extAddr));
                case 0b100 -> {
                    int imm = (size == OperandSize.LONG) ? bus.readLong(extAddr) : bus.readWord(extAddr);
                    yield new EffectiveAddress(AddressingMode.IMMEDIATE, 0, imm);
                }
                default -> throw new UnsupportedOperationException("Modo EA 111/" + reg + " inválido.");
            };
            default -> throw new UnsupportedOperationException("Modo EA " + mode + " inválido.");
        };
    }
}