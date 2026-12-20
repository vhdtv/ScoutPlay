import type { ConviteResponsavelDTO } from "#/api/tipos";

type Situacao = ConviteResponsavelDTO["status"];

export type BotaoConvite = {
	texto: string;
	/** true quando o responsável pode enviar (ou reenviar) o convite */
	podeConvidar: boolean;
};

/** Só atleta menor de idade (idade conhecida e < 18) pode receber convite (D3). */
export function atletaEhMenor(idade: number | null | undefined): boolean {
	return idade != null && idade < 18;
}

/**
 * Texto e estado do botão "Convidar" na busca de atletas (D7), a partir da
 * situação que vem no card da busca (`situacaoConvite`) ou em
 * GET /api/user/{u}/responsavel.
 */
export function botaoConvite(situacao: Situacao | null): BotaoConvite {
	switch (situacao) {
		case "PENDENTE":
			return { texto: "Convite enviado", podeConvidar: false };
		case "ACEITO":
			return { texto: "Vinculado", podeConvidar: false };
		case null:
			return { texto: "Carregando...", podeConvidar: false };
		default:
			// NENHUM, RECUSADO, CANCELADO ou DESVINCULADO: pode convidar de novo
			return { texto: "Convidar", podeConvidar: true };
	}
}
