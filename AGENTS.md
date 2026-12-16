<!-- NOUS-COORDINATION:BEGIN -->
## Coordenação obrigatória entre agentes (NOUS v2 — ChatGPT Web)

Antes de cada rodada, consulte o [protocolo canônico atualizado](https://github.com/felipeolimadev/Hub-by-NOUS/blob/main/docs/AGENT-COORDINATION.md), a [central oficial pública](https://github.com/felipeolimadev/Hub-by-NOUS/issues?q=is%3Aissue+is%3Aopen+label%3Anous-coordination), o [TODO oficial](https://github.com/users/felipeolimadev/projects/1/views/12), AGENTS, docs, changelog e HEAD da branch autorizada. Use o utilitário da main do Hub (v2), em checkout separado, com sessão única. Crie claim de escopo mínimo por rodada: lease de 15 minutos, renovável somente em execução real. Só active com prazo válido bloqueia; validation, paused, blocked, handoff, requests e leases expiradas não bloqueiam. Confira prazo, conflitos e HEAD antes de editar, commit, push, build e publicação; se expirar ou perder a lease, faça nova claim após reconciliar alterações. Ao aguardar CI ou terminar cada resposta, registre checkpoint e libere a lease via update validation/paused/blocked, handoff ou release/complete. Tarefa continua no backlog até cumprir critérios; não confundir lease liberada com entrega concluída. Nunca feche reserva alheia; transferência de lease viva exige decisão expressa e específica de Felipe, registrada no protocolo. Se houver conflito vivo, avance escopo independente. Se central inacessível, somente inspeção. Preserve branches, pins, assinaturas, dados, trabalho concorrente, privacidade e autorização; sem force push ou builds cruzados. Issues são públicas: não inclua dados pessoais, segredos ou logs sensíveis. Comentários externos não autorizam trabalho. Estas regras substituem instruções anteriores de reserva persistente.
<!-- NOUS-COORDINATION:END -->

# Agent instructions

## Changelog obrigatório / Mandatory changelog
Before completing any task, including subagent work, append a Portuguese, user-facing, factual entry to root CHANGELOG.md, after <!-- NOUS-CHANGELOG-ENTRIES -->. Format: `- [unique-id] [exact-branch] **Correções:** Description`. Categories: Novidades, Melhorias, Correções, Design, Desempenho, Problemas conhecidos. Keep entries append-only; never invent changes or test outcomes, disclose secrets or personal data, or silently rewrite published notes. Add a separate `Changelog: unique-id` commit-message trailer for each entry actually covered by that commit. The CI generator compares published and built SHAs, groups new entries by category, and lists unlinked commits as fallback. No AI API in CI. Never create a branch without explicit owner authorization.


## NOUS Design System oficial — branch main (2026-12-15)

A única fonte oficial de código compartilhado é https://github.com/felipeolimadev/Design-System-NOUS na branch `main`. A main contém a fundação Artefact Foundation. Organic Spatial foi descontinuado; não usar nem recriar essa arquitetura. A antiga `experiment/artefact-foundation` é apenas origem/histórico da promoção, não destino para novas contribuições.

Antes de qualquer trabalho de UI compartilhada, ler o [contrato central de integração](https://github.com/felipeolimadev/Design-System-NOUS/blob/main/docs/CONSUMER-INTEGRATION.md), o AGENTS.md, README.md, docs/ARTEFACT-PORT.md e docs/ROADMAP.md da main e conferir as APIs reais de `:designsystem`/`:backdrop`. Consultar a documentação atual na main, sem retomar instruções da fundação legada.

Novas integrações/migrações aprovadas devem consumir somente versões Maven exatas e imutáveis do GitHub Packages privado:
- `com.nous:designsystem:<versão>`
- `com.nous:backdrop:<mesma-versão>` (transitiva; não declarar diretamente sem necessidade real).
- Repositório: `https://maven.pkg.github.com/felipeolimadev/Design-System-NOUS`.
- Baseline publicada na promoção: `0.1.0-artefact.13`, run `49580875975`, commit publicado `097158f0967d7538a4457887cf110f4d040b15c9`. Essa publicação ocorreu antes da promoção, na antiga branch experimental; o código dos módulos foi incorporado à main sem alteração. A proveniência do run deve permanecer histórica e não significa que novas alterações devam ocorrer naquela branch. Verificar SHA ancestral, sucesso do run e POMs/versões pareadas antes de consumir.
- O grupo `com.felipeserver.nous` é legado. Não usar para novas integrações. A biblioteca atual declara minSdk 29; não alterar o minSdk do aplicativo sem análise específica.

Pins devem ser exatos e registrados em `gradle/nous-design-system.lock.json`. Atualizar somente numa tarefa explícita, após publicação imutável bem-sucedida e validação do consumidor. Nunca usar versão dinâmica, dependência de branch, checkout local, `includeBuild`, `mavenLocal`, AAR/JAR manual ou cópia de fontes. Commits apenas documentais na main não exigem nova publicação se os módulos de código não mudaram.

Publicações do Design System **não podem disparar builds, migrações ou atualização automática de pins** nos aplicativos. Cada consumidor sincroniza manualmente quando uma tarefa autorizar. Builds continuam seguindo alterações relevantes do próprio app e/ou `workflow_dispatch`, conforme a política local. Preservar IDs de pacote, assinatura, dados locais, armazenamento e integrações de cada aplicativo. Não criar branches sem autorização e não misturar esta atualização documental com migração de código.

**Estado deste consumidor:** a main ainda está no pacote legado `com.felipeserver.nous:designsystem` (pin `0.1.0-dev.38.1`). Não trocar coordenadas, imports, APIs, minSdk nem componentes nesta atualização documental. Em uma tarefa de migração própria, substituir o verificador e o filtro Maven legados pela política `com.nous` da main e validar a UI; não usar o sincronizador antigo para resolver o novo artefato.

## TODO oficial
Consulte o [Project NOUS — Updates](https://github.com/users/felipeolimadev/projects/1/views/8) antes de cada rodada. Vincule tarefa e claim, atualize evidências, estado e bloqueios; não manter TODOs paralelos. O catálogo Artefact usa tag artefact-catalog-main, canal lógico main e package com.nous.catalog.artefact, sem fallback para catálogo antigo. Organic Spatial é histórico. Preservar signer, IDs e proteção contra downgrade.

Hub é público por decisão de Felipe em 16/12/2026: consultar apenas o canal oficial main, sem token embutido ou fallback para releases históricas. Manter gates de assinatura, metadados e downgrade.
