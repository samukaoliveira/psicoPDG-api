# PsicoPDG • API

Agenda individual de psicopedagogia em Java 25, Spring Boot, Spring Security, JDBC, PostgreSQL e Flyway. A mesma conta do consultório acessa a [web](https://github.com/samukaoliveira/psicoPDG-front) e o [Android](https://github.com/samukaoliveira/psicoPDG-mobile). Uma instância, um profissional e uma agenda, com horários de Brasília.

## Teste local com Docker Compose

Clone a API e o front como pastas irmãs. Use Maven 3.9, JDK 25, Node 22.12+ e Docker com Compose. Em Bash, a partir desta pasta, execute os comandos abaixo. O arquivo de variáveis deve ficar privado. A sequência cria um arquivo novo se ele ainda não existir.

```bash
mvn clean verify
(cd ../psicoPDG-front && npm ci && npm test && npm run build)
umask 077
if [ ! -e .env ]; then
  printf 'DB_USER=psicopdg\nDB_PASSWORD=%s\nSECURITY_USER=agenda\nSECURITY_PASSWORD=%s\nCOOKIE_SECURE=false\n' "$(openssl rand -hex 24)" "$(openssl rand -hex 20)" > .env
fi
docker compose --profile local up -d --build postgres
docker compose --profile local up -d --build
```

Abra [o consultório local](http://127.0.0.1:8088). Consulte SECURITY_USER e SECURITY_PASSWORD no .env local. Os dados do PostgreSQL ficam no volume clinic. Para parar, use `docker compose --profile local down`. Use somente dados fictícios nos testes.

## Neon e implantação

No painel do Neon, escolha um banco dedicado e use a conexão direta do projeto para as migrações. No .env do Compose ou no gerenciador de segredos do servidor, defina as variáveis abaixo. A API aceita a URL do Neon no formato `postgres://` ou `postgresql://` em `DATABASE_URL` e a converte para o formato JDBC. Para usar Neon, rode `docker compose up -d --build` sem o perfil local. Para iniciar somente a API com variáveis já exportadas no ambiente, use `java -jar target/psicopdg-api-0.1.0.jar` na porta 8080.

| Variável | Conteúdo |
|---|---|
| DATABASE_URL | String de conexão do Neon, como `postgres://USUARIO:SENHA@HOST/BASE?sslmode=require`; usuário e senha do banco vêm nessa URL |
| DB_USER, DB_PASSWORD | Credenciais do PostgreSQL local no perfil Compose `local`; também podem acompanhar `JDBC_URL` legado |
| SECURITY_USER, SECURITY_PASSWORD | Login do consultório e senha de 12 caracteres ou mais, até 72 bytes |
| CLINIC_NAME, CLINIC_ADDRESS, CLINIC_PIX | Nome exibido, endereço e chave Pix opcionais |
| COOKIE_SECURE | true por padrão. Use false apenas para desenvolvimento HTTP local |

Termine HTTPS em um proxy que encaminhe para a porta local 8088. Restrinja a rede do banco, mantenha a API atrás do proxy e configure limites de acesso. Não versionar arquivos de ambiente. A sessão fica em memória e expira após 30 minutos sem requisições. Reiniciar a API encerra as sessões.

## Uso e critérios de cobrança

- Cadastre nome e responsável. Marque anamnese anterior apenas na importação de um caso já iniciado. A primeira reserva ativa dos novos pacientes é a anamnese somente com o responsável por R$ 90. Agende os demais horários após essa data. Para mudar a primeira sessão mantendo as seguintes, remaneje o horário da anamnese.
- Cada atendimento dura 50 minutos. O individual custa R$ 80 e vence no dia. O pacote agenda quatro datas separadas por sete dias. Um conflito desfaz a operação inteira. Remarcações posteriores são individuais.
- O pacote tem uma única cobrança com vencimento inicial na primeira sessão ativa. Pix ou dinheiro custam R$ 300 e cartão R$ 315. Alterar o meio recalcula o total. A baixa registra a data do dia. Não há processamento bancário.
- Apenas sessões realizadas contam para o progresso. Falta não consome crédito e mantém a cobrança. Para repor a sessão, edite a data e volte a Agendada. Cancelar todos os horários retira uma cobrança não paga do financeiro. Pagamentos anteriores continuam registrados até reversão manual.
- Use a ficha do paciente para consultar observações. O sistema não inclui contas separadas por profissional, trilha de auditoria das edições nem histórico de versões. Antes de usar prontuários reais, revise controles de acesso, retenção, backups com restauração testada e requisitos de privacidade.

## Contrato HTTP

| Método e rota | Uso |
|---|---|
| GET /api/csrf | Obter token e cookie da sessão |
| POST /api/login | Enviar username e password como formulário, com X-CSRF-TOKEN. Atualizar o token após login |
| GET /api/state | Obter revision, patients, visits e bills. Valores em centavos, datas locais ISO |
| POST /api/patients | id zero para novo, name, guardian, phone e prior |
| POST /api/bookings | patientId, starts, kind e method |
| PUT /api/visits/{id} | starts, status e notes |
| PUT /api/bills/{id} | paid e method |
| POST /api/logout | Invalidar a sessão |

Envie o cookie e X-CSRF-TOKEN nas mutações. Para alterações de dados, use JSON e X-Revision com a revisão obtida na última leitura. O retorno é o estado atualizado. Em conflito HTTP 409, confira a mensagem e atualize a tela antes de repetir. A leitura completa do consultório foi projetada para um acervo pequeno.

## Integração contínua

O fluxo de contas-java foi adaptado para executar Maven verify com JaCoCo, repetir em caso de HTTP 429 e montar a imagem samukaoliveira/psicopdg-api. A publicação ocorre em push com DOCKER_USERNAME e DOCKER_PASSWORD configurados. A análise requer SONAR_HOST_URL e SONAR_TOKEN. A variável SONAR_PROJECT_KEY substitui a chave padrão psicopdg-api quando o SonarQube atribuir outra chave.
