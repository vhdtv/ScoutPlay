import { useNavigate } from "@tanstack/react-router";
import { useState } from "react";
import API from "#/api/API";

const api = new API();

/**
 * Exclusão da conta logada (LGPD). Pede a senha atual e uma confirmação explícita;
 * depois da exclusão a sessão acaba e o usuário volta para a página inicial.
 */
export default function ExcluirConta() {
	const navigate = useNavigate();
	const [senha, setSenha] = useState("");
	const [confirmado, setConfirmado] = useState(false);
	const [excluindo, setExcluindo] = useState(false);
	const [erro, setErro] = useState<string | null>(null);

	const excluir = async (e: React.FormEvent<HTMLFormElement>) => {
		e.preventDefault();
		setErro(null);
		setExcluindo(true);
		try {
			await api.excluirConta(senha);
			navigate({ to: "/" });
		} catch (err) {
			setErro(
				err instanceof Error ? err.message : "Não foi possível excluir a conta",
			);
			setExcluindo(false);
		}
	};

	return (
		<form onSubmit={excluir} className="flex flex-col gap-4">
			<h2 className="text-xl font-bold text-slate-800 mb-1">Conta</h2>
			<div className="border border-red-200 rounded-lg p-4 flex flex-col gap-3">
				<h3 className="font-bold text-red-700">Excluir conta</h3>
				<p className="text-slate-600 text-sm">
					Seus dados pessoais, perfil, posts, mídias, seguidores e vínculos
					serão apagados. Comentários em posts de outras pessoas ficam como
					"[comentário removido]". Esta ação não pode ser desfeita.
				</p>
				{erro && (
					<div
						role="alert"
						className="px-4 py-2.5 bg-red-50 border border-red-200 text-red-700 text-sm rounded-lg"
					>
						{erro}
					</div>
				)}
				<label className="flex flex-col gap-1 text-sm text-slate-700">
					Senha atual
					<input
						type="password"
						name="senha"
						autoComplete="current-password"
						required
						value={senha}
						onChange={(e) => setSenha(e.target.value)}
						className="py-2 px-3 border border-gray-200 rounded-md focus:outline-none focus:border-slate-400"
					/>
				</label>
				<label className="flex items-center gap-2 text-sm text-slate-700">
					<input
						type="checkbox"
						checked={confirmado}
						onChange={(e) => setConfirmado(e.target.checked)}
					/>
					Entendo que a exclusão é permanente.
				</label>
				<button
					type="submit"
					disabled={!confirmado || senha === "" || excluindo}
					className="self-start px-4 py-2 rounded-lg bg-red-600 text-white text-sm font-bold disabled:opacity-50 disabled:cursor-not-allowed cursor-pointer"
				>
					{excluindo ? "Excluindo..." : "Excluir minha conta"}
				</button>
			</div>
		</form>
	);
}
