package assembler; 

import java.util.List;
import java.util.Map;

@FunctionalInterface
public interface InstructionEncoder {
    List<Integer> encode(ParsedLine line, int pc, Map<String, Integer> labels, boolean pass1);
}