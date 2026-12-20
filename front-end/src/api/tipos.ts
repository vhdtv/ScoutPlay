import type { UUID } from "node:crypto";

export type UserSummaryDTO = {
	username: string;
	nome: string;
	iniciais: string;
	fotoPerfil: string | null;
	sobrenome: string | null;
	posicao?: string;
	tipoConta?: string[];
};

export type UserProfileDTO = UserSummaryDTO & {
	idade: number;
	tipoConta: TipoContaDTO[];
	detalhesPerfil: UserProfileDetailDTO;
	posts: PostDTO[];
	souEu?: boolean;
	configuracoes?: ConfigItemDTO;
	seguidores?: number;
	seguindo?: number;
	souSeguidor?: boolean;
	/** olheiro logado já tem este atleta na Minha Lista */
	naMinhaLista?: boolean;
};

export type TipoContaDTO = "ATLETA" | "RESPONSAVEL";

export type ConviteResponsavelDTO = {
	responsavel: UserSummaryDTO;
	atletaUsername: string;
	status:
		| "PENDENTE"
		| "ACEITO"
		| "RECUSADO"
		| "CANCELADO"
		| "DESVINCULADO"
		| "NENHUM";
};

export type UserProfileDetailDTO = {
	RESPONSAVEL?: UserSummaryDTO[];
	PE_DOMINANTE?: string;
	CIDADE?: string;
	POSICOES?: string[];
	CLUBES?: PassagemUsuarioEmClubeDTO[];
	[v: string]: unknown;
};

export type PassagemUsuarioEmClubeDTO = {
	url: string;
	nome: string;
	data: {
		inicio: Date;
		fim?: Date;
	};
};

export type PostDataInputDTO = {
	titulo: string;
	descricao?: string;
	arquivo: File;
};

export type PostDataOutputDTO = {
	url: string;
	titulo: string;
	descricao?: string;
	src: string;
	poster: string;
	criadoEm: Date;
	tipoMidia: "VIDEO" | "IMAGE";
	autor: UserSummaryDTO;
};

export type PostHighlightDTO = {
	texto: string;
	contador: number;
};

export type PostDetailsDTO = PostDTO & {
	autor: UserSummaryDTO;
	metadados: { segueConta: boolean };
};

export type SearchParamsDTO = {
	peDominante?: "DIREITO" | "ESQUERDO";
	cidade?: string;
	posicoes?: UUID[];
	potencialDeCraques: boolean;
};

export type SearchResultsOutputDTO = {
	dados: SearchedItem[];
};

export type SearchedItem =
	| { tipo: "PERFIL"; dado: UserSummaryDTO }
	| { tipo: "POST"; dado: PostDataOutputDTO };

export type PostDTO = {
	url: UUID;
	titulo: string;
	descricao: string | null;
	interacoes: {
		/* Fala se o perfil que está logado já deu like no post */
		deuLike: boolean;
		quantidadeLike: number;
		destaques?: PostHighlightDTO[];
	};
	criadoEm: Date;
	media: {
		poster?: string;
		mimeType: HTMLSourceElement["type"];
		src: string;
	};
};

export type ConfigItemDTO = {
	OLHEIROS_PODEM_CONECTAR_PELO_WHATSAPP?: boolean;
	OCULTAR_INFORMACOES_PESSOAIS_PUBLICAMENTE?: boolean;
};

export type CommentDTO = {
	id: string;
	por: UserSummaryDTO;
	texto: string;
	quantidadeLike: number;
	euCurti: boolean;
	respostas: CommentDTO[];
};

export type MensagemDTO = {
	autor: "IA" | "USUARIO";
	texto: string;
};

export type AtletaCardDTO = {
	username: string;
	nome: string;
	sobrenome: string | null;
	iniciais: string;
	fotoPerfil: string | null;
	idade: number | null;
	posicao: string | null;
	peDominante: string | null;
	clubesAnteriores: string | null;
	seguidores: number;
	/** Só vem quando quem busca é RESPONSAVEL (T26). */
	situacaoConvite?: ConviteResponsavelDTO["status"];
};

export type AvaliacaoDTO = {
	id: string;
	nota: number;
	comentario: string | null;
	olheiro: UserSummaryDTO;
	criadoEm: string;
};
