// Páginas da professora (professora/*.html)
// Por enquanto as telas dela são protótipos com dados fixos no HTML; este
// script só confere se quem abriu é a professora e liga o botão "Sair".
// Quando as rotas /professor/** existirem, cada tela ganha o próprio script.

import { exigirPerfil } from "../sessao.js";

exigirPerfil("PROFESSOR");
