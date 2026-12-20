// @vitest-environment jsdom

import { afterEach, describe, expect, it, vi } from "vitest";
import API from "./API";

const arquivo = new File(["x"], "foto.png", { type: "image/png" });

describe("API de posts", () => {
	afterEach(() => {
		vi.unstubAllGlobals();
	});

	it("repassa a mensagem do servidor quando a publicação é rejeitada", async () => {
		vi.stubGlobal(
			"fetch",
			vi.fn().mockResolvedValue(
				new Response(
					JSON.stringify({
						success: false,
						errorCode: "BAD_REQUEST",
						message: "Tipo de arquivo não suportado",
					}),
					{ status: 400, headers: { "Content-Type": "application/json" } },
				),
			),
		);

		await expect(
			new API().criarPost({ arquivo, titulo: "Gol", descricao: "" }),
		).rejects.toThrow("Tipo de arquivo não suportado");
	});

	it("devolve o post criado quando a publicação dá certo", async () => {
		vi.stubGlobal(
			"fetch",
			vi.fn().mockResolvedValue(
				new Response(
					JSON.stringify({
						success: true,
						data: { url: "abc", titulo: "Gol", tipoMidia: "IMAGE" },
					}),
					{ status: 200, headers: { "Content-Type": "application/json" } },
				),
			),
		);

		const post = await new API().criarPost({
			arquivo,
			titulo: "Gol",
			descricao: "",
		});
		expect(post.url).toBe("abc");
		expect(post.titulo).toBe("Gol");
	});

	it("repassa a mensagem do 413 quando o arquivo passa do limite", async () => {
		const resposta413 = () =>
			new Response(
				JSON.stringify({
					success: false,
					errorCode: "PAYLOAD_TOO_LARGE",
					message: "Arquivo maior que o limite de 10MB.",
				}),
				{ status: 413, headers: { "Content-Type": "application/json" } },
			);
		vi.stubGlobal(
			"fetch",
			vi.fn().mockImplementation(async () => resposta413()),
		);

		await expect(
			new API().criarPost({ arquivo, titulo: "Gol", descricao: "" }),
		).rejects.toThrow("Arquivo maior que o limite de 10MB.");
		await expect(new API().atualizarFotoPerfil(arquivo)).rejects.toThrow(
			"Arquivo maior que o limite de 10MB.",
		);
	});
});
