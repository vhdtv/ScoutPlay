// @vitest-environment jsdom

import { isRedirect } from "@tanstack/react-router";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { exigirSessao, redirecionarInicio } from "./sessao";

function respostaSessao(status: number) {
	const corpo =
		status === 200
			? { success: true, data: { username: "ana_silva", roles: ["ATLETA"] } }
			: { success: false, message: "Não autenticado" };
	return new Response(JSON.stringify(corpo), {
		status,
		headers: { "Content-Type": "application/json" },
	});
}

async function capturarRedirect(promessa: Promise<unknown>) {
	try {
		await promessa;
	} catch (erro) {
		if (isRedirect(erro)) return erro.options.to;
		throw erro;
	}
	return null;
}

describe("guard de sessão", () => {
	beforeEach(() => {
		// localStorage vazio, como num F5 em aba nova: só o cookie decide.
		localStorage.clear();
		vi.restoreAllMocks();
	});

	it("deixa entrar com sessão válida mesmo sem nada no localStorage", async () => {
		const fetchMock = vi.fn().mockResolvedValue(respostaSessao(200));
		vi.stubGlobal("fetch", fetchMock);

		expect(await capturarRedirect(exigirSessao())).toBeNull();
		expect(fetchMock).toHaveBeenCalledWith(
			expect.stringMatching(/\/api\/session$/),
			expect.objectContaining({ credentials: "include" }),
		);
	});

	it("manda para /login sem sessão, mesmo com usuário antigo no localStorage", async () => {
		localStorage.setItem("__usuario", "sessao_antiga");
		vi.stubGlobal("fetch", vi.fn().mockResolvedValue(respostaSessao(401)));

		expect(await capturarRedirect(exigirSessao())).toBe("/login");
	});

	it("manda para /login quando o backend está fora do ar", async () => {
		vi.stubGlobal("fetch", vi.fn().mockRejectedValue(new TypeError("offline")));

		expect(await capturarRedirect(exigirSessao())).toBe("/login");
	});

	it("página inicial vai para /feed logado e /login deslogado", async () => {
		vi.stubGlobal("fetch", vi.fn().mockResolvedValue(respostaSessao(200)));
		expect(await capturarRedirect(redirecionarInicio())).toBe("/feed");

		vi.stubGlobal("fetch", vi.fn().mockResolvedValue(respostaSessao(401)));
		expect(await capturarRedirect(redirecionarInicio())).toBe("/login");
	});
});
