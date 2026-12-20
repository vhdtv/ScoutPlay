import { describe, expect, it } from "vitest";
import { alturaEmMetros, alturaParaCampo, formatarAltura } from "./altura";

describe("formatarAltura", () => {
	it("formata metros no padrão pt-BR", () => {
		expect(formatarAltura("1.82")).toBe("1,82 m");
		expect(formatarAltura(1.9)).toBe("1,90 m");
	});

	it("aceita vírgula como separador", () => {
		expect(formatarAltura("1,76")).toBe("1,76 m");
	});

	it("converte valor antigo gravado em centímetros", () => {
		expect(formatarAltura("182")).toBe("1,82 m");
	});

	it("devolve null quando não há altura válida", () => {
		expect(formatarAltura(undefined)).toBeNull();
		expect(formatarAltura("")).toBeNull();
		expect(formatarAltura("abc")).toBeNull();
		expect(formatarAltura("0")).toBeNull();
	});
});

describe("alturaEmMetros", () => {
	it("normaliza o texto digitado para metros", () => {
		expect(alturaEmMetros("1,78")).toBe(1.78);
		expect(alturaEmMetros("178")).toBe(1.78);
		expect(alturaEmMetros(" 1.70 ")).toBe(1.7);
	});
});

describe("alturaParaCampo", () => {
	it("mostra a altura gravada com vírgula e sem unidade", () => {
		expect(alturaParaCampo("1.82")).toBe("1,82");
		expect(alturaParaCampo("182")).toBe("1,82");
	});

	it("devolve vazio quando não há altura válida", () => {
		expect(alturaParaCampo(undefined)).toBe("");
		expect(alturaParaCampo("abc")).toBe("");
	});
});
