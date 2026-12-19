package assembler;

import java.util.HashMap;
import java.util.Map;

import instruction.ADD;
import instruction.DBF;
import instruction.LEA;
import instruction.MOVE;
import instruction.MOVEQ;
import instruction.NOP;
import instruction.STOP;

public final class InstructionSet {

    private final Map<String, InstructionEncoder> encoders = new HashMap<>();

    public InstructionSet() {
        registerDefaults();
    }

    private void registerDefaults() {
        register("NOP", new NOP());
        register("STOP", new STOP());
        
        register("MOVE", new MOVE());
        register("MOVEQ", new MOVEQ());
        
        register("LEA", new LEA());
        register("DBF", new DBF());
        register("DBRA", new DBF()); // apelido padrão do 68000 para DBF
        register("ADD", new ADD());
    }

    public void register(String mnemonic, InstructionEncoder encoder) {
        String key = mnemonic.toUpperCase();
        if (encoders.containsKey(key)) {
            throw new IllegalArgumentException("Instrução já registrada: " + key);
        }
        encoders.put(key, encoder);
    }

    public InstructionEncoder find(String mnemonic) {
        if (mnemonic == null) {
            return null;
        }
        return encoders.get(mnemonic.toUpperCase());
    }
}