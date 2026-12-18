import { describe, expect, it } from "vitest";
import { atletaEhMenor, botaoConvite } from "./conviteResponsavel";

describe("atletaEhMenor", () => {
	it("menor de 18 recebe convite", () => {
		expect(atletaEhMenor(15)).toBe(true);
		expect(atletaEhMenor(17)).toBe(true);
	});

	it("maior de idade ou sem idade não recebe convite", () => {
		expect(atletaEhMenor(18)).toBe(false);
		expect(atletaEhMenor(25)).toBe(false);
		expect(atletaEhMenor(null)).toBe(false);
	});
});

describe("botaoConvite", () => {
	it("sem convite mostra Convidar habilitado", () => {
		expect(botaoConvite("NENHUM")).toEqual({
			texto: "Convidar",
			podeConvidar: true,
		});
		expect(botaoConvite("RECUSADO").podeConvidar).toBe(true);
	});

	it("convite pendente ou vínculo aceito desabilita o botão", () => {
		expect(botaoConvite("PENDENTE")).toEqual({
			texto: "Convite enviado",
			podeConvidar: false,
		});
		expect(botaoConvite("ACEITO")).toEqual({
			texto: "Vinculado",
			podeConvidar: false,
		});
	});

	it("enquanto carrega a situação não deixa convidar", () => {
		expect(botaoConvite(null).podeConvidar).toBe(false);
	});
});
