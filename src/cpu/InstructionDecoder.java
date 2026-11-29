package cpu;

import instruction.Instruction;
import instruction.InstructionType;
import memory.MemoryBus;

public class InstructionDecoder {

    public Instruction decode(int pc, MemoryBus bus) {
        int opcode = bus.readWord(pc);

        // 1. STOP #$xxxx -> 0100 1110 0111 0010 ($4E72) + palavra imediata de 16 bits
        if (opcode == 0x4E72) {
            int immediateSr = bus.readWord(pc + 2);
            return new Instruction(InstructionType.STOP, opcode, 0, 0, immediateSr, 4);
        }

        // 2. MOVEQ #<data8>, Dn -> 0111 rrr0 dddddddd
        if ((opcode & 0xF100) == 0x7000) {
            int destReg = (opcode >>> 9) & 0x7;
            // Extensão de sinal de 8 bits para 32 bits
            int data8 = (byte) (opcode & 0xFF);
            return new Instruction(InstructionType.MOVEQ, opcode, 0, destReg, data8, 2);
        }

        // 3. ADD.L Dm, Dn -> 1101 rrr0 1000 0mmm (opmode = 010, modo ea = 000)
        if ((opcode & 0xF1F8) == 0xD080) {
            int destReg = (opcode >>> 9) & 0x7;
            int srcReg = opcode & 0x7;
            return new Instruction(InstructionType.ADD_L_DN_TO_DN, opcode, srcReg, destReg, 0, 2);
        }

        // 4. SUB.L Dm, Dn -> 1001 rrr0 1000 0mmm (opmode = 010, modo ea = 000)
        if ((opcode & 0xF1F8) == 0x9080) {
            int destReg = (opcode >>> 9) & 0x7;
            int srcReg = opcode & 0x7;
            return new Instruction(InstructionType.SUB_L_DN_TO_DN, opcode, srcReg, destReg, 0, 2);
        }

        return new Instruction(InstructionType.ILLEGAL, opcode, 0, 0, 0, 2);
    }
}