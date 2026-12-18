import { createFileRoute } from "@tanstack/react-router";
import { redirecionarInicio } from "#/auth/sessao";

export const Route = createFileRoute("/")({
	// Sem SSR: a sessão é checada no navegador, que tem o cookie (T16).
	ssr: false,
	beforeLoad: () => redirecionarInicio(),
});
