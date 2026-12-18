import { redirect } from "@tanstack/react-router";
import API from "#/api/API";

/**
 * Guard das rotas que exigem login.
 *
 * A decisão vem só de `GET /api/session` (cookie HttpOnly `access_token`),
 * nunca do localStorage. Por isso as rotas protegidas usam `ssr: false`:
 * o guard e o loader rodam no navegador, que manda o cookie. No SSR não há
 * cookie nem localStorage e o usuário logado era mandado para /login no F5.
 */
export async function exigirSessao(api: API = new API()): Promise<void> {
	if (!(await api.validarSessao())) throw redirect({ to: "/login" });
}

/** Página inicial: logado vai para o feed, senão para o login. */
export async function redirecionarInicio(api: API = new API()): Promise<never> {
	if (await api.validarSessao()) throw redirect({ to: "/feed" });
	throw redirect({ to: "/login" });
}
