import { describe, expect, it } from "vitest";
import { formatarDataHora } from "./formatarData";

describe("formatarDataHora", () => {
	it("formata data ISO no padrão pt-BR", () => {
		// sem fuso no texto: o JS interpreta como horário local
		expect(formatarDataHora("2026-12-18T18:24:57.123")).toBe(
			"18/12/2026 às 18:24",
		);
	});

	it("respeita o fuso informado pela API", () => {
		// o mesmo instante em fusos diferentes deve mostrar o mesmo horário local
		const comOffset = formatarDataHora("2026-12-18T18:24:57.123-03:00");
		expect(formatarDataHora("2026-12-18T21:24:57.123Z")).toBe(comOffset);
		expect(comOffset).toBe(
			formatarDataHora(new Date(Date.UTC(2026, 11, 18, 21, 24, 57))),
		);
	});

	it("aceita objeto Date", () => {
		expect(formatarDataHora(new Date(2026, 0, 5, 9, 7))).toBe(
			"05/01/2026 às 09:07",
		);
	});

	it("devolve o texto original quando não é data", () => {
		expect(formatarDataHora("ontem")).toBe("ontem");
	});
});
