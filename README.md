# CineREST — Cliente da API REST da TMDB

Trabalho de **Sistemas Distribuídos** — PUC Minas, Poços de Caldas.

Aplicação **desktop em Java (Swing)** que consome a API REST da **TMDB (The Movie Database)**.
Com ela dá para listar filmes populares e em cartaz, buscar pelo título e ver os detalhes, o elenco e o pôster de cada filme.
Todas as chamadas usam o método HTTP **GET**. A janela mostra um log de cada requisição: URL, código HTTP, tempo e tamanho da resposta.

> Este produto usa a API da TMDB, mas não é endossado nem certificado pela TMDB.

## Requisitos

- Java **11 ou mais novo** (JDK para compilar; JRE basta para rodar o `.jar`)
- Acesso à internet
- Uma chave gratuita da API da TMDB

## 1. Obter a chave da API (uma vez só)

1. Crie uma conta em https://www.themoviedb.org/signup e confirme o e-mail.
2. Acesse https://www.themoviedb.org/settings/api e solicite uma chave do tipo **Developer**.
3. Copie a **API Key** (32 caracteres). O **API Read Access Token** (começa com `eyJ`) também funciona.

## 2. Informar a chave ao programa (escolha uma opção)

- **Opção A (mais fácil):** abra o programa. Se não houver chave configurada, ele pede a chave numa janela e a salva em `config.properties`.
- **Opção B:** copie `config.properties.exemplo` para `config.properties`, na mesma pasta do `.jar` ou na raiz do projeto, e preencha:
  ```
  tmdb.api.key=SUA_CHAVE_AQUI
  ```
- **Opção C:** defina a variável de ambiente `TMDB_API_KEY`.

## 3. Executar

### Pelo `.jar` já compilado (pasta `dist/`)

```
cd dist
java -jar CineREST.jar
```

No Windows também dá para dar dois cliques em `dist/executar.bat`. No Linux ou macOS, use `dist/executar.sh`.

### Pelo NetBeans

1. **File → Open Project** e selecione a pasta `CineREST`. O NetBeans reconhece o projeto pelo `pom.xml`, que é um projeto Maven.
2. Clique com o botão direito no projeto e escolha **Run**, ou aperte **F6**.
3. Para gerar o `.jar`, use **Clean and Build** (Shift+F11). O arquivo é criado em `target/CineREST.jar`.

## 4. Teste operacional

### Teste pela interface gráfica

1. Ao abrir, a lista **Populares** é carregada sozinha. No log aparece `GET .../movie/popular ... -> HTTP 200`.
2. Clique em um filme. Os detalhes, o elenco e o pôster aparecem à direita, e o log mostra os GETs em `/movie/{id}` e `/movie/{id}/credits`.
3. Digite `Matrix` no campo de busca e aperte **Buscar** ou Enter. Aparece o `GET .../search/movie?query=Matrix`.
4. Clique em **Em cartaz (BR)**. Aparece o `GET .../movie/now_playing?region=BR`.
5. Use **Próxima ▶** para mudar de página. Repare no parâmetro `page=2` no log.

### Teste pelo terminal (sem janela)

```
java -jar CineREST.jar --teste
java -jar CineREST.jar --teste "Interestelar"
```

O programa executa as 5 chamadas GET, imprime os resultados e termina com
`TESTE CONCLUÍDO COM SUCESSO: todas as chamadas GET responderam HTTP 200.`
Se a chave estiver errada, a API responde **HTTP 401** e o programa mostra a mensagem de erro dela.

## Estrutura do código

| Classe | Papel |
|---|---|
| `CineREST` | Ponto de entrada (`main`); abre a janela ou roda o `--teste` |
| `TmdbClient` | Cliente HTTP: monta as URLs, autentica, faz os GETs e trata os erros |
| `Json` | Parser JSON próprio (o projeto não tem dependências externas) |
| `Filme` | Modelo de um filme nas listas de resultados |
| `Config` | Lê e grava a chave da API |
| `JanelaPrincipal` | Interface Swing; as chamadas rodam em `SwingWorker` para a janela não travar |

## Equipe

- Afonso Provesi Neto
- _(nome do integrante 2)_
- _(nome do integrante 3)_
# CineREST
# CineREST
