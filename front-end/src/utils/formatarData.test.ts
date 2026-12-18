import { describe, expect, it } from "vitest";
import { formatarDataHora } from "./formatarData";

describe("formatarDataHora", () => {
	it("formata data ISO no padrão pt-BR", () => {
		// sem fuso no texto: o JS interpreta como horário local
		expect(formatarDataHora("2026-12-18T18:24:57.123")).toBe(
			"18/12/2026 às 18:24",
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
