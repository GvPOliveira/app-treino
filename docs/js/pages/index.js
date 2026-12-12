// Página: endereço principal (index.html)
// Manda quem já está logado pro início do seu perfil e quem não está pro login.

import { api } from "../api.js";
import { inicioDoPerfil } from "../sessao.js";

const usuario = await api.get("/me"); // sem login, o api.js já manda pro login
location.replace(inicioDoPerfil(usuario));
