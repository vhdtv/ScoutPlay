import { useEffect, useState } from "react";
import API from "#/api/API";
import type { ConviteResponsavelDTO } from "#/api/tipos";
import ProfilePicture from "#/components/ui/ProfilePicture";

const api = new API();

/**
 * Convites de responsável recebidos pelo atleta logado.
 * O vínculo só vale depois que o atleta aceita (decisão D3).
 */
export default function ConvitesResponsavel() {
	const [convites, setConvites] = useState<ConviteResponsavelDTO[]>([]);
	const [carregando, setCarregando] = useState(true);
	const [respondendo, setRespondendo] = useState<string | null>(null);
	const [mensagem, setMensagem] = useState<string | null>(null);
	const [erro, setErro] = useState<string | null>(null);

	useEffect(() => {
		api
			.listarConvitesResponsavel()
			.then(setConvites)
			.catch((e: Error) => setErro(e.message))
			.finally(() => setCarregando(false));
	}, []);

	const responder = async (
		responsavelUsername: string,
		resposta: "aceitar" | "recusar",
	) => {
		if (respondendo) return;
		setRespondendo(responsavelUsername);
		setErro(null);
		setMensagem(null);
		try {
			const convite = await api.responderConviteResponsavel(
				responsavelUsername,
				resposta,
			);
			// aceitar vincula um único responsável e descarta os outros convites
			setConvites((atuais) =>
				resposta === "aceitar"
					? []
					: atuais.filter(
							(c) => c.responsavel.username !== responsavelUsername,
						),
			);
			setMensagem(
				convite.status === "ACEITO"
					? `${convite.responsavel.nome} agora é seu responsável.`
					: "Convite recusado.",
			);
		} catch (e) {
			setErro(
				e instanceof Error ? e.message : "Não foi possível responder o convite",
			);
		} finally {
			setRespondendo(null);
		}
	};

	return (
		<div className="flex flex-col gap-4">
			<h2 className="text-xl font-bold text-slate-800 mb-1">Responsável</h2>
			<p className="text-slate-500 text-sm">
				Atletas menores de idade podem aceitar o convite de um responsável. O
				vínculo só vale depois do seu aceite.
			</p>
			{mensagem && (
				<div className="px-4 py-2.5 bg-green-50 border border-green-200 text-green-700 text-sm rounded-lg">
					{mensagem}
				</div>
			)}
			{erro && (
				<div className="px-4 py-2.5 bg-red-50 border border-red-200 text-red-700 text-sm rounded-lg">
					{erro}
				</div>
			)}
			{carregando && <p className="text-slate-400 text-sm">Carregando...</p>}
			{!carregando && convites.length === 0 && (
				<p className="text-slate-400 text-sm">Nenhum convite pendente.</p>
			)}
			{convites.map((convite) => (
				<div
					key={convite.responsavel.username}
					className="flex items-center gap-3 bg-slate-50 rounded-lg p-3"
				>
					<div className="w-10 h-10 rounded-full overflow-hidden bg-slate-200 shrink-0">
						<ProfilePicture
							user={convite.responsavel}
							className="w-full h-full"
						/>
					</div>
					<div className="grow">
						<p className="text-sm font-semibold text-slate-700">
							{convite.responsavel.nome} {convite.responsavel.sobrenome ?? ""}
						</p>
						<p className="text-xs text-slate-400">
							@{convite.responsavel.username} quer ser seu responsável
						</p>
					</div>
					<button
						type="button"
						onClick={() => responder(convite.responsavel.username, "aceitar")}
						disabled={respondendo !== null}
						className="px-3 py-1.5 rounded-full text-sm font-semibold bg-emerald-600 text-white hover:bg-emerald-700 disabled:opacity-50"
					>
						Aceitar
					</button>
					<button
						type="button"
						onClick={() => responder(convite.responsavel.username, "recusar")}
						disabled={respondendo !== null}
						className="px-3 py-1.5 rounded-full text-sm font-semibold border border-slate-300 text-slate-600 hover:bg-slate-100 disabled:opacity-50"
					>
						Recusar
					</button>
				</div>
			))}
		</div>
	);
}
