package assembler;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import memory.MemoryBus;

public class Assembler68K {

	private final AssemblyParser parser = new AssemblyParser();
	private final InstructionSet instructionSet = new InstructionSet();

	public record AssemblyResult(int startAddress, int bytesWritten, int instructionCount) {
	}

	public AssemblyResult assemble(String sourceCode, MemoryBus memory, int startAddress) {

		String[] rawLines = sourceCode.split("\\R");
		List<ParsedLine> lines = new ArrayList<>();
		Map<String, Integer> symbolTable = new HashMap<>();

		// Parse inicial
		for (int i = 0; i < rawLines.length; i++) {
			ParsedLine parsed = parser.parseLine(i + 1, rawLines[i]);
			if (parsed != null) {
				lines.add(parsed);
			}
		}

		// 1ª PASSAGEM: Mapeia labels e calcula o endereço de cada instrução
		int currentAddr = startAddress;
		for (ParsedLine line : lines) {
			if (line.label() != null) {
				symbolTable.put(line.label(), currentAddr);
			}
			if (line.mnemonic() != null) {
				List<Integer> words = encodeInstruction(line, currentAddr, symbolTable, true);
				currentAddr += words.size() * 2;
			}
		}

		// 2ª PASSAGEM: Monta os opcodes definitivos (com labels resolvidas) e grava na
		// Memória
		int writeAddr = startAddress;
		int instructionCount = 0;
		for (ParsedLine line : lines) {
			if (line.mnemonic() == null)
				continue;
			List<Integer> words = encodeInstruction(line, writeAddr, symbolTable, false);
			for (int word : words) {
				memory.writeWord(writeAddr, word);
				writeAddr += 2;
			}
			instructionCount++;
		}

		return new AssemblyResult(startAddress, writeAddr - startAddress, instructionCount);
	}

	private List<Integer> encodeInstruction(ParsedLine line, int pc, Map<String, Integer> labels, boolean pass1) {
		String mnemonic = line.mnemonic();
		InstructionEncoder encoder = instructionSet.find(mnemonic);
		if (encoder == null) {
			throw new IllegalArgumentException("Linha " + line.lineNumber() + ": instrução não suportada: " + mnemonic);
		}
		return encoder.encode(line, pc, labels, pass1);
	}
}