package assembler;

import java.util.List;

public record ParsedLine(int lineNumber, String label, String mnemonic, OperandSize size, List<String> operands) {
}