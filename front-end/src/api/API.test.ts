// @vitest-environment jsdom

import { beforeEach, describe, expect, it, vi } from "vitest";
import API from "./API";

describe("API de autenticação", () => {
	beforeEach(() => {
		localStorage.clear();
		vi.restoreAllMocks();
	});

	it("salva somente o resumo da sessão após login", async () => {
		vi.stubGlobal(
			"fetch",
			vi.fn().mockResolvedValue(
				new Response(
					JSON.stringify({
						data: {
							nome: "Ana",
							sobrenome: "Silva",
							username: "ana_silva",
							iniciais: "AS",
							fotoPerfil: null,
							tipoConta: ["ATLETA"],
						},
					}),
					{ status: 200, headers: { "Content-Type": "application/json" } },
				),
			),
		);

		const api = new API();
		await api.fazerLogin("ana@example.com", "Senha123!");

		expect(api.obterDadosUsuarioNoNavegador()).toBe("ana_silva");
		expect(api.obterTipoContaUsuario()).toEqual(["ATLETA"]);
		expect(localStorage.getItem("access_token")).toBeNull();
	});

	it("mostra a mensagem do servidor quando o login é rejeitado com 401", async () => {
		vi.stubGlobal(
			"fetch",
			vi.fn().mockResolvedValue(
				new Response(
					JSON.stringify({
						success: false,
						errorCode: "UNAUTHORIZED",
						message: "Email ou senha inválidos",
					}),
					{ status: 401, headers: { "Content-Type": "application/json" } },
				),
			),
		);

		const api = new API();
		await expect(api.fazerLogin("ana@example.com", "errada")).rejects.toThrow(
			"Email ou senha inválidos",
		);
		expect(api.obterDadosUsuarioNoNavegador()).toBeNull();
	});

	it("limpa o cache local quando o servidor rejeita a sessão", async () => {
		localStorage.setItem("__usuario", "sessao_antiga");
		localStorage.setItem("__tipoConta", JSON.stringify(["OLHEIRO"]));
		vi.stubGlobal(
			"fetch",
			vi.fn().mockResolvedValue(new Response(null, { status: 401 })),
		);

		const api = new API();
		expect(await api.validarSessao()).toBe(false);
		expect(api.obterDadosUsuarioNoNavegador()).toBeNull();
		expect(api.obterTipoContaUsuario()).toEqual([]);
	});

	it("atualiza identidade e papéis usando a sessão do servidor", async () => {
		vi.stubGlobal(
			"fetch",
			vi
				.fn()
				.mockResolvedValue(
					new Response(
						JSON.stringify({ data: { username: "bia", roles: ["OLHEIRO"] } }),
						{ status: 200, headers: { "Content-Type": "application/json" } },
					),
				),
		);

		const api = new API();
		expect(await api.validarSessao()).toBe(true);
		expect(api.obterDadosUsuarioNoNavegador()).toBe("bia");
		expect(api.obterTipoContaUsuario()).toEqual(["OLHEIRO"]);
	});
});

describe("API de convite de responsável", () => {
	beforeEach(() => {
		vi.restoreAllMocks();
	});

	it("aceita convite pela rota do atleta logado", async () => {
		const fetchMock = vi.fn().mockResolvedValue(
			new Response(
				JSON.stringify({
					success: true,
					data: {
						responsavel: { username: "maria_mae", nome: "Maria" },
						atletaUsername: "joao",
						status: "ACEITO",
					},
				}),
				{ status: 200, headers: { "Content-Type": "application/json" } },
			),
		);
		vi.stubGlobal("fetch", fetchMock);

		const convite = await new API().responderConviteResponsavel(
			"maria_mae",
			"aceitar",
		);

		expect(convite.status).toBe("ACEITO");
		expect(fetchMock.mock.calls[0][0]).toMatch(
			/\/api\/convites-responsavel\/maria_mae\/aceitar$/,
		);
		expect(fetchMock.mock.calls[0][1]).toMatchObject({
			method: "POST",
			credentials: "include",
		});
	});

	it("mostra a mensagem do servidor quando o convite não existe", async () => {
		vi.stubGlobal(
			"fetch",
			vi.fn().mockResolvedValue(
				new Response(
					JSON.stringify({
						success: false,
						message: "Convite não encontrado",
					}),
					{ status: 404, headers: { "Content-Type": "application/json" } },
				),
			),
		);

		await expect(
			new API().responderConviteResponsavel("outro", "aceitar"),
		).rejects.toThrow("Convite não encontrado");
	});

	it("responsável cancela convite e desfaz vínculo com DELETE", async () => {
		const resposta = (status: string) =>
			new Response(
				JSON.stringify({
					success: true,
					data: {
						responsavel: { username: "maria_mae", nome: "Maria" },
						atletaUsername: "joao",
						status,
					},
				}),
				{ status: 200, headers: { "Content-Type": "application/json" } },
			);
		const fetchMock = vi
			.fn()
			.mockResolvedValueOnce(resposta("CANCELADO"))
			.mockResolvedValueOnce(resposta("DESVINCULADO"));
		vi.stubGlobal("fetch", fetchMock);
		const api = new API();

		expect((await api.cancelarConviteResponsavel("joao")).status).toBe(
			"CANCELADO",
		);
		expect((await api.desvincularResponsavel("joao")).status).toBe(
			"DESVINCULADO",
		);
		expect(fetchMock.mock.calls[0][0]).toMatch(
			/\/api\/user\/joao\/responsavel\/convite$/,
		);
		expect(fetchMock.mock.calls[1][0]).toMatch(
			/\/api\/user\/joao\/responsavel$/,
		);
		for (const chamada of fetchMock.mock.calls) {
			expect(chamada[1]).toMatchObject({
				method: "DELETE",
				credentials: "include",
			});
		}
	});

	it("mostra a mensagem do servidor quando o vínculo não é do responsável", async () => {
		vi.stubGlobal(
			"fetch",
			vi.fn().mockResolvedValue(
				new Response(
					JSON.stringify({
						success: false,
						message: "Vínculo não encontrado",
					}),
					{ status: 404, headers: { "Content-Type": "application/json" } },
				),
			),
		);

		await expect(new API().desvincularResponsavel("joao")).rejects.toThrow(
			"Vínculo não encontrado",
		);
	});
});

describe("API de exclusão de conta", () => {
	beforeEach(() => {
		localStorage.clear();
		vi.restoreAllMocks();
	});

	it("envia a senha no DELETE /user e limpa a sessão local", async () => {
		localStorage.setItem("__usuario", "ana_silva");
		const fetchMock = vi.fn().mockResolvedValue(
			new Response(JSON.stringify({ success: true, data: true }), {
				status: 200,
				headers: { "Content-Type": "application/json" },
			}),
		);
		vi.stubGlobal("fetch", fetchMock);

		const api = new API();
		await api.excluirConta("Senha123!");

		expect(fetchMock.mock.calls[0][0]).toMatch(/\/api\/user$/);
		expect(fetchMock.mock.calls[0][1]).toMatchObject({
			method: "DELETE",
			credentials: "include",
			body: JSON.stringify({ senha: "Senha123!" }),
		});
		expect(api.obterDadosUsuarioNoNavegador()).toBeNull();
	});

	it("mantém a sessão e mostra a mensagem quando a senha está errada", async () => {
		localStorage.setItem("__usuario", "ana_silva");
		vi.stubGlobal(
			"fetch",
			vi
				.fn()
				.mockResolvedValue(
					new Response(
						JSON.stringify({ success: false, message: "Senha incorreta" }),
						{ status: 400, headers: { "Content-Type": "application/json" } },
					),
				),
		);

		const api = new API();
		await expect(api.excluirConta("errada")).rejects.toThrow("Senha incorreta");
		expect(api.obterDadosUsuarioNoNavegador()).toBe("ana_silva");
	});
});

describe("API de avaliação e lista do olheiro", () => {
	beforeEach(() => {
		vi.restoreAllMocks();
	});

	it("mostra a mensagem do servidor quando a avaliação é recusada", async () => {
		vi.stubGlobal(
			"fetch",
			vi.fn().mockResolvedValue(
				new Response(
					JSON.stringify({
						success: false,
						message: "Só é possível avaliar contas de atleta",
					}),
					{ status: 409, headers: { "Content-Type": "application/json" } },
				),
			),
		);

		const api = new API();
		await expect(api.avaliarAtleta("outro_olheiro", 7)).rejects.toThrow(
			"Só é possível avaliar contas de atleta",
		);
	});

	it("mostra a mensagem do servidor quando a lista recusa a conta", async () => {
		vi.stubGlobal(
			"fetch",
			vi.fn().mockResolvedValue(
				new Response(
					JSON.stringify({
						success: false,
						message: "Só é possível adicionar contas de atleta à sua lista",
					}),
					{ status: 409, headers: { "Content-Type": "application/json" } },
				),
			),
		);

		const api = new API();
		await expect(api.adicionarAShortlist("outro_olheiro")).rejects.toThrow(
			"Só é possível adicionar contas de atleta à sua lista",
		);
	});
});

describe("API de busca de atletas", () => {
	it("mostra a mensagem do servidor quando a busca falha", async () => {
		vi.stubGlobal(
			"fetch",
			vi.fn().mockResolvedValue(
				new Response(
					JSON.stringify({
						success: false,
						errorCode: "BAD_REQUEST",
						message: "Página inválida",
					}),
					{ status: 400, headers: { "Content-Type": "application/json" } },
				),
			),
		);

		await expect(new API().buscarAtletas({ page: -1 })).rejects.toThrow(
			"Página inválida",
		);
	});
});
