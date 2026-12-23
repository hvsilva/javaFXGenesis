//NAME
//LEA -- Load Effective Address
//
//SYNOPSIS
//LEA <ea>,An
//
//Size = Long
//
//FUNCTION
//The effective address is computed and loaded into an address
//register. All 32 bits of the address register are affected.
//
//FORMAT
//-----------------------------------------------------------------
//|15 |14 |13 |12 |11 |10 | 9 | 8 | 7 | 6 | 5 | 4 | 3 | 2 | 1 | 0 |
//|---|---|---|---|-----------|---|---|---|-----------|-----------|
//| 0 | 1 | 0 | 0 | REGISTER  | 1 | 1 | 1 |    MODE   | REGISTER  |
//-----------------***********-------------***********=============
//                  An (0..7)                source <ea>
//
//REGISTER
//Source <ea> specifies effective address operand, addressing modes
//allowed are:
//--------------------------------- -------------------------------
//|Addressing Mode|Mode| Register | |Addressing Mode|Mode|Register|
//|-------------------------------| |-----------------------------|
//|      Dn       | -  |     -    | |    Abs.W      |111 |  000   |
//|-------------------------------| |-----------------------------|
//|      An       | -  |     -    | |    Abs.L      |111 |  001   |
//|-------------------------------| |-----------------------------|
//|     (An)      |010 |N° reg. An| |   (d16,PC)    |111 |  010   |
//|-------------------------------| |-----------------------------|
//|     (An)+     | -  |     -    | |   (d8,PC,Xi)  |111 |  011   |
//|-------------------------------| |-----------------------------|
//|    -(An)      | -  |     -    | |   (bd,PC,Xi)  |111 |  011   |
//|-------------------------------| |-----------------------------|
//|    (d16,An)   |101 |N° reg. An| |([bd,PC,Xi],od)|111 |  011   |
//|-------------------------------| |-----------------------------|
//|   (d8,An,Xi)  |110 |N° reg. An| |([bd,PC],Xi,od)|111 |  011   |
//|-------------------------------| |-----------------------------|
//|   (bd,An,Xi)  |110 |N° reg. An| |    #data      | -  |   -    |
//|-------------------------------| -------------------------------
//|([bd,An,Xi]od) |110 |N° reg. An|
//|-------------------------------|
//|([bd,An],Xi,od)|110 |N° reg. An|
//---------------------------------
//
//SIZE
//Long (32-bit effective address loaded into An)
//
//RESULT
//X - Not affected.
//N - Not affected.
//Z - Not affected.
//V - Not affected.
//C - Not affected.

package instruction;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import assembler.InstructionEncoder;
import assembler.OperandUtils;
import assembler.ParsedLine;

public final class LEA implements InstructionEncoder {

	@Override
	public List<Integer> encode(ParsedLine line, int pc, Map<String, Integer> labels, boolean pass1) {
		OperandUtils.requireOperands(line, 2);
		int ln = line.lineNumber();
		String eaStr = line.operands().get(0).trim();
		String destStr = line.operands().get(1).trim();

		int an = OperandUtils.parseAddressRegister(destStr, ln);
		List<Integer> extWords = new ArrayList<>();
		int eaCode = encodeEffectiveAddress(eaStr, ln, labels, pass1, extWords);

		int opcode = 0x4000 | ((an & 0x7) << 9) | (0b111 << 6) | (eaCode & 0x3F);
		List<Integer> words = new ArrayList<>(1 + extWords.size());
		words.add(opcode);
		words.addAll(extWords);
		return words;
	}

	private int encodeEffectiveAddress(String eaStr, int lineNumber, Map<String, Integer> labels, boolean pass1,
			List<Integer> extWords) {
		String clean = eaStr;
		boolean forceLong = false;
		boolean forceShort = false;

		String upper = clean.toUpperCase();
		if (upper.endsWith(".L")) {
			forceLong = true;
			clean = clean.substring(0, clean.length() - 2).trim();
		} else if (upper.endsWith(".W")) {
			forceShort = true;
			clean = clean.substring(0, clean.length() - 2).trim();
		}

		if (clean.startsWith("$") || clean.startsWith("0x") || clean.startsWith("0X") || labels.containsKey(clean)
				|| pass1) {
			int addr;
			if (!pass1 && labels.containsKey(clean)) {
				addr = labels.get(clean);
			} else if (clean.startsWith("$") || clean.startsWith("0x") || clean.startsWith("0X")) {
				addr = OperandUtils.parseLiteral(clean, lineNumber);
			} else {
				addr = 0x0000_0000;
				forceLong = true;
			}

			boolean fitsShort = (addr >= -32768 && addr <= 32767) || (addr >= 0 && addr <= 0x7FFF);
			if (!forceShort && (forceLong || !fitsShort)) {
				extWords.add((addr >>> 16) & 0xFFFF);
				extWords.add(addr & 0xFFFF);
				return 0b111_001;
			} else {
				extWords.add(addr & 0xFFFF);
				return 0b111_000;
			}
		}

		if (clean.startsWith("(") && clean.endsWith(")")) {
			String inner = clean.substring(1, clean.length() - 1).trim();

			// Modo indireto: (A0)
			if (!inner.contains(",")) {
				int reg = OperandUtils.parseAddressRegister(inner, lineNumber);
				return (0b010 << 3) | (reg & 0x7);
			}

			// Modo indexado: (A0,D0.W)
			String[] parts = inner.split(",");

			if (parts.length != 2) {
				throw new IllegalArgumentException("Linha " + lineNumber + ": endereço indexado inválido: " + eaStr);
			}

			int baseRegister = OperandUtils.parseAddressRegister(parts[0], lineNumber);

			String index = parts[1].trim().toUpperCase();

			if (!index.matches("[DA][0-7]\\.[WL]")) {
				throw new IllegalArgumentException(
						"Linha " + lineNumber + ": registrador indexador inválido: " + index);
			}

			boolean addressIndex = index.charAt(0) == 'A';
			int indexRegister = index.charAt(1) - '0';
			boolean longIndex = index.endsWith(".L");

			int extensionWord = (addressIndex ? 0x8000 : 0) | (indexRegister << 12) | (longIndex ? 0x0800 : 0);

			extWords.add(extensionWord);

			return (0b110 << 3) | (baseRegister & 0x7);
		}

		int openParen = clean.indexOf('(');
		if (openParen > 0 && clean.endsWith(")")) {
			String dispStr = clean.substring(0, openParen).trim();
			String regStr = clean.substring(openParen + 1, clean.length() - 1).trim();
			int disp = OperandUtils.parseLiteral(dispStr, lineNumber);
			int reg = OperandUtils.parseAddressRegister(regStr, lineNumber);
			extWords.add(disp & 0xFFFF);
			return (0b101 << 3) | (reg & 0x7);
		}

		throw new IllegalArgumentException("Linha " + lineNumber + ": operando <ea> não suportado em LEA: " + eaStr);
	}
}