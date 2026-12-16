# Changelog

Registro contínuo de alterações. Entradas novas devem indicar a branch exata e possuir ID único.

<!-- NOUS-CHANGELOG-ENTRIES -->
- [hybrid-changelog-v1] [main] **Melhorias:** O histórico de mudanças combina notas registradas pelos agentes e commits não documentados, organizado por categoria na release e no Updates.

- [updates-main-ds-policy-001] [main] **Melhorias:** Atualiza as instruções do consumidor para usar a main oficial do NOUS Design System e versões Maven imutáveis, preservando pins legados até migração deliberada e bloqueando builds cruzados automáticos.

- [updates-folio-artefact-001] [main] **Correções:** Reconhece o canal experimental Folio Artefact e suas releases imutáveis, identifica novas versões pelo código numérico da tag CI e confere pacote, versão, digest e assinatura no APK antes de instalar. Mantém a release principal e a confirmação de instalação experimental.

- [nous-coordination-v1] [main] **Infraestrutura:** Adota coordenação obrigatória por Issues privadas do Hub e Project #1; nenhuma alteração funcional ou de distribuição.

- [updates-catalog-governance-20261216] [main] **Correções:** Atualiza o catálogo Artefact e remove Spatial Sample da lista ativa, sem modificar verificações de assinatura e versão; centraliza o TODO.

- [updates-public-hub-20261216] [main] **Correções:** Habilita consulta pública do canal oficial do Hub sem credenciais, sem oferecer releases antigas como atualizações.

- [coordination-v2-20261216] [main] **Melhorias:** Adota leases temporárias e checkpoints não bloqueantes do NOUS v2, sem alterar aplicativo ou pin.
