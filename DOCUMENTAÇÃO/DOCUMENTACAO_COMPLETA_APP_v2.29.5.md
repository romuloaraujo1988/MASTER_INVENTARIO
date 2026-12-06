# 📱 Documentação Completa - SIHCP Mobile App

**Versão:** `2.29.8` (Build `84`)  
**Última atualização do app:** `13/11/2026` · **Revisão documental:** `13/11/2026`  
**Sistema:** Sistema de Histórico e Coleta Patrimonial — IFMT

> **Nota:** Este arquivo mantém o nome original para preservar links existentes, mas seu conteúdo já contempla integralmente as entregas até a versão **`2.29.8` (Build `84`)**.

---

## 📋 Sumário

1. [Visão Geral](#1-visão-geral)
2. [Arquitetura](#2-arquitetura)
3. [Funcionalidades Principais](#3-funcionalidades-principais)
4. [Fluxos de Uso](#4-fluxos-de-uso)
5. [Modo Online vs Offline](#5-modo-online-vs-offline)
6. [Segurança e Autenticação](#6-segurança-e-autenticação)
7. [Sincronização](#7-sincronização)
8. [Configuração Inicial](#8-configuração-inicial)
9. [Requisitos Funcionais (`RF-M01` a `RF-M72`)](#9-requisitos-funcionais-rf-m01-a-rf-m72)
10. [Requisitos Não Funcionais (`RNF-01` a `RNF-28`)](#10-requisitos-não-funcionais-rnf-01-a-rnf-28)
11. [Diagramas UML e Arquiteturais](#11-diagramas-uml-e-arquiteturais)
12. [Histórico de Versões Recentes](#12-histórico-de-versões-recentes)
13. [Documentação Relacionada](#13-documentação-relacionada)

---

## 1. Visão Geral

App Android nativo para coleta patrimonial em campo, integrado ao sistema SIHCP do IFMT.

### Stack Técnica

| Camada | Tecnologia |
|--------|------------|
| Linguagem | Kotlin `1.9.10` |
| UI | Android Views + Material Design 3 |
| Arquitetura | Clean Architecture + MVVM |
| Injeção de Dependência | Hilt (Dagger `2.48`) |
| Banco Local | Room `2.6.1` (SQLite v19) + SQLCipher `4.6.1` |
| Networking | Retrofit `2.9.0` + OkHttp `4.12.0` (REST + WebSocket) |
| Imagens | Glide |
| QR Code | ZXing |
| Reactive | Kotlin Flow + Coroutines |
| Background Tasks | WorkManager |
| Min SDK | 23 (Android 6.0) |
| Target SDK | 34 (Android 14) |

### Componentes do Sistema

```
┌──────────────────────┐         ┌────────────────────┐         ┌──────────────────────┐
│  App Android         │         │  Servidor          │         │  Desktop Swing       │
│  (Kotlin)            │ ◄────► │  Spring Boot       │ ◄────► │  (Java)              │
│  Coleta em campo     │  HTTP   │  API REST + JWT    │  JDBC   │  Administração       │
└──────────────────────┘         └────────┬───────────┘         └──────────────────────┘
                                          │
                                          ▼
                                ┌────────────────────┐
                                │  PostgreSQL        │
                                │  sispatrimonio     │
                                └────────────────────┘
```

---

## 2. Arquitetura

### Clean Architecture + MVVM

```
┌─────────────────────────────────────────────────────────────┐
│ Presentation Layer (UI)                                     │
│ - Activities / Fragments                                    │
│ - ViewModels (HiltViewModel)                                │
│ - States (sealed classes)                                   │
└──────────────────────┬──────────────────────────────────────┘
                       │ chama
                       ▼
┌─────────────────────────────────────────────────────────────┐
│ Domain Layer (Regras de Negócio)                            │
│ - Use Cases                                                 │
│ - Domain Models (puros, sem Android)                        │
│ - Repository Interfaces                                     │
└──────────────────────┬──────────────────────────────────────┘
                       │ implementa
                       ▼
┌─────────────────────────────────────────────────────────────┐
│ Data Layer                                                  │
│ - Repository Implementations                                │
│ - Local: Room DAOs + Entities                               │
│ - Remote: Retrofit APIs + DTOs                              │
│ - Mappers (Domain ↔ Entity ↔ DTO)                           │
└─────────────────────────────────────────────────────────────┘
```

### Estrutura de Pastas

```
com.inventario.mobile/
├── data/
│   ├── local/
│   │   ├── dao/              # ColetaDao, PatrimonioDao, SalaDao
│   │   ├── entity/           # ColetaEntity, PatrimonioEntity
│   │   └── database/         # AppDatabase
│   ├── remote/
│   │   ├── api/              # Retrofit interfaces
│   │   └── dto/              # DTOs de rede
│   ├── mapper/               # Conversores entre camadas
│   └── repository/           # Implementações
│
├── domain/
│   ├── model/                # Modelos de domínio (puros Kotlin)
│   ├── repository/           # Interfaces (contratos)
│   └── usecase/              # Casos de uso
│
├── presentation/
│   ├── login/                # Tela de login + biometria
│   ├── setup/                # InitialSetupActivity (v2.29.5)
│   ├── main/                 # Activity principal + navigation
│   ├── dashboard/            # Tela inicial
│   ├── scanner/              # QR Code scanner
│   ├── coleta/               # Telas de coleta
│   ├── coletas/              # Lista e visualização
│   ├── sala/                 # Seleção de salas
│   ├── statistics/           # Exportação de relatórios
│   ├── settings/             # Configurações
│   └── validation/           # Validação de patrimônios
│
├── di/                       # Módulos Hilt
│   ├── ApiModule.kt          # Retrofit + OkHttp + Interceptors
│   ├── DatabaseModule.kt     # Room
│   ├── RepositoryModule.kt   # Bind de interfaces
│   └── ...
│
├── network/                  # Interceptors customizados
├── security/                 # Biometria, PIN, Keystore
├── worker/                   # WorkManager (sync, fotos)
└── utils/                    # PreferencesManager, NetworkMonitor, etc.
```

---

## 3. Funcionalidades Principais

### 3.1 Coleta de Patrimônios

| Tipo | Quando usar | Identificação |
|------|-------------|---------------|
| **QR Code** | Plaqueta legível | Câmera lê o código automaticamente |
| **Manual** | QR ilegível mas número visível | Usuário digita o número |
| **Por Descrição** | Sem identificação clara | Busca por descrição entre não coletados |
| **Sem Etiqueta** | Item sem plaqueta nem identificação | Cadastra com foto + descrição livre |

### 3.2 Funcionalidades de Apoio

- **Sala fixada** — destaque visual e atalho para sala atual
- **Modo rápido (estado fixo)** — pula confirmação de estado a cada coleta
- **Coleta com foto** — opcional para itens com etiqueta, obrigatória para sem etiqueta
- **Validação prévia** — consulta servidor antes de permitir coleta (online)
- **Histórico de scans** — todas as leituras realizadas
- **Dashboard** — estatísticas em tempo real

### 3.3 Relatórios e Exportação

| Recurso | Formato | Restrição de perfil |
|---------|---------|---------------------|
| Exportação geral | PDF, Excel (TSV), CSV | CONSULTA+ |
| Relatório fotográfico | PDF, XLSX (com fotos) | SUPERVISOR+ |
| Filtros | Por sala, status, tipo | — |

---

## 4. Fluxos de Uso

### 4.1 Primeira Instalação (v2.29.5+)

```
[Splash 5s]
     ↓
[isServerConfigured?]
     │
     ├── NÃO → [InitialSetupActivity]
     │           ├── Digita IP + Porta
     │           ├── Testa Conexão
     │           └── Continuar → [LoginActivity]
     │
     └── SIM → [LoginActivity]
                 ├── Login + senha
                 ├── (opcional) Cadastro biométrico
                 └── [MainActivity / Dashboard]
```

### 4.2 Coleta de Patrimônio

```
[Dashboard]
     ↓
[Selecionar Sala]
     ↓
[Escolher tipo: QR / Manual / Descrição]
     ↓
[Validação no Servidor (se online)]
     ↓
[Preencher Estado + Observação + Foto opcional]
     ↓
[Registrar]
     ↓
[Coleta salva localmente] ──→ [Sync em background]
```

### 4.3 Sincronização Automática

```
[Periódico via SyncScheduler (política KEEP)]
     ↓
[WorkManager dispara ColetaSyncWorker]
     ↓
[Verifica: tem internet / Wi-Fi? bateria OK?]
     ↓
[SincronizarColetasPendentesUseCase]
     │
     ├── BATCH (várias coletas com clienteUuid idempotente)
     │     ↓
     │     [se falhar: fallback individual]
     │
     ↓
[SincronizarColetasDoServidorUseCase]
     │
     ├── Baixa coletas do servidor
     ├── Atualiza/insere localmente
     └── Remove coletas excluídas no servidor (v2.29.5+)
```

---

## 5. Modo Online vs Offline

### 5.1 O que funciona offline

✅ **Todas as operações de coleta:**
- QR Code, manual, por descrição, sem etiqueta
- Visualização de coletas anteriores
- Busca e filtros
- Modo rápido e sala fixada

### 5.2 O que exige internet

❌ **Operações que dependem do servidor:**
- Login inicial (primeira autenticação)
- Configuração inicial do servidor
- Sincronização (envio/recebimento)
- Exportação de relatórios (PDF/XLSX/CSV)
- Relatório fotográfico
- Renovação de sessão expirada

### 5.3 Estratégia Híbrida de Verificação de Duplicatas (v2.29.5)

| Estado | Verificação | Comportamento |
|--------|-------------|---------------|
| **Online** | Servidor (fonte de verdade) | Permite recoletar items excluídos |
| **Offline** | Cache local (Room) | Bloqueia duplicatas reais |
| **Reconexão** | Sync remove cache antigo | Limpeza automática |

### 5.4 Modo Offline Forçado

O app permite forçar modo offline mesmo com internet disponível, útil para:
- Economizar dados móveis em locais com sinal fraco
- Testar comportamento offline
- Trabalhar quando o servidor está em manutenção

Configuração: **Settings → Modo Offline Forçado**.

---

## 6. Segurança e Autenticação

### 6.1 Camadas de Segurança

```
1. Comunicação HTTPS (em produção)
2. JWT com refresh automático (RefreshTokenInterceptor)
3. SharedPreferences criptografado (EncryptedSharedPreferences)
4. Biometria opcional para login local
5. PIN de 6 dígitos (alternativa à biometria)
6. Rate limiting de login (proteção anti-força-bruta no servidor)
7. Sanitização de logs (sem vazar tokens em release)
```

### 6.2 Perfis de Usuário

| Perfil | Hierarquia | Pode |
|--------|------------|------|
| **CONSULTA** | 1 (mínimo) | Visualizar dados, dashboard |
| **COLETOR** | 2 | + Registrar coletas |
| **SUPERVISOR** | 3 | + Relatórios gerenciais, gerar relatório fotográfico |
| **ADMIN** | 4 (máximo) | + Excluir coletas, gerenciar usuários |

### 6.3 Gestão de Sessão

- **Access Token (JWT):** 1 hora de validade
- **Refresh Token:** 14 dias de validade
- **Renovação automática:** transparente para o usuário (intercepta 401)
- **Sessão completamente expirada:** força novo login
- **Login offline:** permitido se já houve login bem-sucedido naquele dispositivo + biometria/PIN configurados

---

## 7. Sincronização

### 7.1 Tipos de Sync

| Tipo | Trigger | Frequência | Mecanismo |
|------|---------|------------|-----------|
| **Background** | Automático | A cada 30 min | WorkManager |
| **Manual** | Usuário | Sob demanda | Botão "Sincronizar" |
| **Reenvio** | Usuário | Item específico | Long-click + "Reenviar" |
| **Pull-to-refresh** | Usuário | Manual na lista | Arrastar para baixo |

### 7.2 Sync de Envio (App → Servidor)

```kotlin
SincronizarColetasPendentesUseCase()
  ↓
1. Busca coletas com sincronizado = false
  ↓
2. Tenta enviar em LOTE (batch sync)
  ↓
3. Se falhar: fallback para envio individual
  ↓
4. Atualiza local com servidorId retornado
  ↓
5. Marca como sincronizado = true
```

### 7.3 Sync de Recebimento (Servidor → App)

```kotlin
SincronizarColetasDoServidorUseCase()
  ↓
1. Busca todas coletas do servidor
  ↓
2. Identifica novas, atualizadas e excluídas
  ↓
3. Insere/atualiza no Room
  ↓
4. Remove coletas locais que não existem mais no servidor (v2.29.5)
  ↓
5. Retorna SyncResult com estatísticas
```

### 7.4 Constraints do WorkManager

```kotlin
Constraints.Builder()
    .setRequiredNetworkType(if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
    .setRequiresBatteryNotLow(true)                 // Quando economia de bateria ativa
    .build()

PeriodicWorkRequestBuilder<ColetaSyncWorker>(interval, MINUTES, 15, MINUTES)
    .setConstraints(constraints)
    .setBackoffCriteria(
        BackoffPolicy.EXPONENTIAL,                  // Retry exponencial (30s iniciais)
        30, SECONDS
    )
```

---

## 8. Configuração Inicial

### 8.1 Tela de Setup (v2.29.5)

Antes desta versão, o IP do servidor (`10.14.250.214`) era hardcoded no APK. Agora:

**Fluxo:**
1. **Splash detecta** que `isServerConfigured() == false`
2. **InitialSetupActivity** é exibida
3. Usuário **digita IP + porta**
4. **Botão "Testar"** valida conexão real com `/api/mobile/health`
5. **Botão "Continuar"** habilita após teste bem-sucedido
6. **Configuração persiste** em EncryptedSharedPreferences
7. **Próximas aberturas** vão direto ao login

**Vantagens:**
- ✅ Sem IP hardcoded
- ✅ Onboarding guiado
- ✅ Validação prévia evita problemas
- ✅ Funciona com qualquer servidor

### 8.2 Alteração Posterior do IP

O usuário pode alterar o IP a qualquer momento na tela de login (campo "IP do Servidor"). Não precisa reinstalar.

### 8.3 Reset Completo

Para forçar a tela de configuração novamente:
- **Configurações Android → Apps → SIHCP → Armazenamento → Limpar dados**
- ⚠️ Apaga coletas pendentes não sincronizadas

---

## 9. Requisitos Funcionais (`RF-M01` a `RF-M72`)

Todos os requisitos abaixo correspondem a funcionalidades implementadas e verificadas no código-fonte da versão `2.29.8` (`versionCode 84`).

### 9.1 Autenticação, Setup Inicial e Controle de Acesso

| ID | Módulo | Descrição do Requisito Funcional | Status |
|---|---|---|---|
| `RF-M01` | Autenticação | Permitir login com usuário e senha via API REST com emissão de JWT (Access Token + Refresh Token). | Implementado |
| `RF-M02` | Autenticação | Permitir autenticação biométrica local (impressão digital / reconhecimento facial via AndroidX Biometric `1.1.0`). | Implementado |
| `RF-M03` | Autenticação | Renovar automaticamente o token JWT expirado via `RefreshTokenInterceptor` de forma thread-safe. | Implementado |
| `RF-M04` | Autenticação | Controlar sessão ativa com logout seguro (`SessionManager.logout()`) limpando credenciais e timestamps. | Implementado |
| `RF-M05` | Autenticação | Aplicar controle de acesso baseado em perfis hierárquicos (`CONSULTA`, `COLETOR`, `SUPERVISOR`, `ADMIN`). | Implementado |
| `RF-M66` | Setup Inicial | Exibir tela de configuração inicial dinâmica de IP/porta do servidor (`InitialSetupActivity`) com teste em `/api/mobile/health`. | Implementado |
| `RF-M69` | Segurança | Exibir tela de recuperação controlada (`KeystoreRecoveryActivity`) caso o Android Keystore seja invalidado, além de PIN local de 6 dígitos (`PinAuthManager`). | Implementado |

### 9.2 Dashboard, Estatísticas e Monitoramento ao Vivo

| ID | Módulo | Descrição do Requisito Funcional | Status |
|---|---|---|---|
| `RF-M06` | Dashboard | Exibir KPIs do inventário ativo: total de patrimônios, coletados, pendentes e percentual de conclusão (`DashboardUiMapper`). | Implementado |
| `RF-M07` | Dashboard | Renderizar gráficos de evolução temporal das coletas com `MPAndroidChart`. | Implementado |
| `RF-M08` | Dashboard | Apresentar distribuição do progresso por sala e setores pendentes. | Implementado |
| `RF-M09` | Dashboard | Suportar busca por comando de voz (`VoiceSearchManager` e `VoiceCommandParser`). | Implementado |
| `RF-M10` | Dashboard | Exibir ranking de coletores (`TopColetorAdapter` / `RankingsFragment`). | Implementado |
| `RF-M55` | Estatísticas | Exibir progresso consolidado e projeção de término do inventário (`OverviewFragment`). | Implementado |
| `RF-M56` | Estatísticas | Calcular métricas de tempo médio por coleta e desempenho de captura. | Implementado |
| `RF-M57` | Estatísticas | Exibir distribuição de coletas por método (`QR_CODE`, `BARCODE`, `MANUAL`, `DESCRICAO`, `SEM_ETIQUETA`). | Implementado |
| `RF-M67` | Monitor Live | Conectar via WebSocket (`/ws-coletas-live`, `RealtimeColetasManager`) para exibir feed de coletas em tempo real na `CollectionViewActivity`. | Implementado |

### 9.3 Coleta Patrimonial e Scanner Óptico

| ID | Módulo | Descrição do Requisito Funcional | Status |
|---|---|---|---|
| `RF-M11` | Coleta | Registrar coleta patrimonial por leitura óptica de QR Code. | Implementado |
| `RF-M12` | Coleta | Registrar coleta patrimonial por leitura óptica de código de barras. | Implementado |
| `RF-M13` | Coleta | Registrar coleta manual por digitação do número de tombamento (`ManualCollectionActivity`). | Implementado |
| `RF-M14` | Coleta | Registrar coleta por seleção de descrição com sugestões e autocomplete (`DescricaoSelectionActivity`). | Implementado |
| `RF-M15` | Coleta | Cadastrar bens sem etiqueta com descrição, categoria e fotografia obrigatória (`ItemSemEtiquetaActivity`). | Implementado |
| `RF-M16` | Coleta | Validar pré-coleta verificando existência e status do patrimônio no banco local/servidor (`ColetaValidator`). | Implementado |
| `RF-M17` | Coleta | Verificar duplicidade de coleta antes da confirmação (modo híbrido servidor + banco local). | Implementado |
| `RF-M18` | Coleta | Detectar automaticamente divergência de localização (sala encontrada diferente da sala de origem) e estado de conservação. | Implementado |
| `RF-M19` | Coleta | Registrar a sala/localização física onde o bem foi encontrado. | Implementado |
| `RF-M20` | Coleta | Registrar o estado de conservação do bem conforme classificação patrimonial (`BOM`, `REGULAR`, `OCIOSO`, `RECUPERAVEL`, `ANTIECONOMICO`, `IRRECUPERAVEL`). | Implementado |
| `RF-M21` | Coleta | Capturar e anexar foto do bem (obrigatória para item sem etiqueta; opcional ou por exceção nos demais modos). | Implementado |
| `RF-M22` | Coleta | Registrar coordenadas GPS opcionais da coleta (`NetworkLocationManager`). | Implementado |
| `RF-M23` | Coleta | Permitir registro de observações livres associadas à coleta. | Implementado |
| `RF-M24` | Coleta | Fornecer feedback multimodal (visual, sonoro via `SoundUtils` e tátil via `VibrationHelper`). | Implementado |
| `RF-M25` | Coleta | Registrar métricas de tempo de leitura e preenchimento (`ScanMetricsTracker`). | Implementado |
| `RF-M26` | Scanner | Realizar leitura contínua de QR Code via ZXing + CameraX (`ScannerActivity` / `CustomCaptureActivity`). | Implementado |
| `RF-M27` | Scanner | Realizar leitura de códigos de barras lineares. | Implementado |
| `RF-M28` | Scanner | Validar instantaneamente o número lido no cache local Room para resposta imediata em campo. | Implementado |
| `RF-M29` | Scanner | Exibir foto de referência por descrição (`FotoReferenciaHelper`) para auxiliar na conferência física. | Implementado |
| `RF-M30` | Scanner | Manter histórico cronológico local de scans realizados (`HistoricoScansActivity`). | Implementado |
| `RF-M68` | Scanner | Exibir barra de atalhos rápidos na câmera ao vivo (*Sem etiqueta / Manual / Descrição*) via `ColetaShortcutNavigator` e permitir troca de câmera/flash. | Implementado |
| `RF-M72` | Coleta | Permitir coleta forçada (`forcarColeta = true`) quando o usuário confirma explicitamente a recoleta de etiqueta duplicada mesmo em modo offline. | Implementado |

### 9.4 Sincronização, Offline-First e Integridade

| ID | Módulo | Descrição do Requisito Funcional | Status |
|---|---|---|---|
| `RF-M31` | Sincronização | Operar em modo 100% offline-first salvando todas as coletas localmente em Room + SQLCipher. | Implementado |
| `RF-M32` | Sincronização | Permitir sincronização manual sob demanda (`SyncActivity` / `SyncManager`). | Implementado |
| `RF-M33` | Sincronização | Executar sincronização periódica automática em segundo plano via WorkManager (`ColetaSyncWorker` via `SyncScheduler`). | Implementado |
| `RF-M34` | Sincronização | Enviar coletas pendentes em lote (`POST /api/mobile/coletas/batch`) para reduzir latência e tráfego. | Implementado |
| `RF-M35` | Sincronização | Aplicar fallback individual automático caso o envio em lote falhe parcialmente. | Implementado |
| `RF-M36` | Sincronização | Aplicar retentativa automática com backoff exponencial em falhas temporárias de rede. | Implementado |
| `RF-M37` | Sincronização | Monitorar qualidade da conexão e reconexão automática (`NetworkQualityMonitor`, `NetworkConnectivityObserver`). | Implementado |
| `RF-M38` | Sincronização | Realizar upload multipart de fotos de coleta em segundo plano via `PhotoSyncWorker` (preferencialmente Wi-Fi). | Implementado |
| `RF-M39` | Sincronização | Sincronizar cache local de fotos de referência e sugestões de descrição (`SincronizarFotosReferenciaUseCase`, `SincronizarSugestoesDescricaoUseCase`). | Implementado |
| `RF-M40` | Sincronização | Exibir indicador global de conectividade (`OfflineIndicator`) e contagem de pendências/erros. | Implementado |
| `RF-M41` | Sincronização | Listar e diagnosticar coletas pendentes e com erro (`PendingCollectionsActivity`). | Implementado |
| `RF-M42` | Sincronização | Permitir reenvio individual ou exclusão de coleta pendente com erro recuperável (`ReenviarColetaUseCase`, `ExcluirColetaPendenteUseCase`). | Implementado |
| `RF-M70` | Sincronização | Validar coletas excluídas no servidor em modo híbrido online/offline e limpar registros órfãos locais durante o sync. | Implementado |
| `RF-M71` | Integridade | Garantir idempotência no reenvio de coletas via `clienteUuid` (Room v19) e enviar valores reais de divergência para recálculo no servidor. | Implementado |

### 9.5 Inventário, Salas, Filtros, Exportação e Configurações

| ID | Módulo | Descrição do Requisito Funcional | Status |
|---|---|---|---|
| `RF-M43` | Salas | Listar salas com paginação eficiente via Paging 3 (`SalaPagingSource`, `SalaSelectionActivity`). | Implementado |
| `RF-M44` | Salas | Permitir busca rápida de salas por nome ou código. | Implementado |
| `RF-M45` | Salas | Filtrar salas por setor organizacional. | Implementado |
| `RF-M46` | Filtros | Filtrar listagens de inventário e coletas por status (`Todos`, `Coletados`, `Pendentes`, `Divergências`). | Implementado |
| `RF-M47` | Filtros | Filtrar patrimônios por sala e setor (`FiltrosActivity`, `InventarioPorSalaFragment`). | Implementado |
| `RF-M48` | Filtros | Filtrar patrimônios por servidor responsável (`InventarioPorResponsavelFragment`). | Implementado |
| `RF-M49` | Filtros | Realizar busca rápida por número de tombamento ou descrição (`QuickSearchActivity`). | Implementado |
| `RF-M50` | Exportação | Gerar e compartilhar relatório de auditoria em PDF (`PdfGenerator` / iText 7) com estatísticas. | Implementado |
| `RF-M51` | Exportação | Exportar relatório em formato Excel (`ExcelGenerator`). | Implementado |
| `RF-M52` | Exportação | Exportar relatório em formato CSV (`CsvGenerator`). | Implementado |
| `RF-M53` | Exportação | Baixar relatório fotográfico de itens sem etiqueta em PDF/Excel (restrito a `SUPERVISOR` e `ADMIN`, via `@DownloadClient`). | Implementado |
| `RF-M54` | Exportação | Aplicar filtros de sala e status na exportação de relatórios (`ExportFragment`). | Implementado |
| `RF-M58` | Configurações | Permitir alteração do endereço/porta do servidor na tela de configurações (`SettingsActivity`). | Implementado |
| `RF-M59` | Configurações | Habilitar/desabilitar sincronização automática em segundo plano. | Implementado |
| `RF-M60` | Configurações | Restringir sincronização automática apenas a redes Wi-Fi. | Implementado |
| `RF-M61` | Configurações | Executar diagnóstico de conectividade e latência com o servidor (`NetworkDiagnosticActivity`). | Implementado |
| `RF-M62` | Configurações | Permitir limpeza controlada de cache local de inventários antigos (`LimparCacheDeOutrosInventariosUseCase`). | Implementado |
| `RF-M63` | Inventário | Identificar e vincular automaticamente o inventário ativo retornado pelo servidor. | Implementado |
| `RF-M64` | Inventário | Visualizar acervo e coletas em abas (`InventarioTabsActivity` e `ColetasUnificadaActivity`). | Implementado |
| `RF-M65` | Inventário | Exibir tela de detalhes completos do patrimônio com atalho para coleta direta (`PatrimonioDetailActivity`). | Implementado |

---

## 10. Requisitos Não Funcionais (`RNF-01` a `RNF-28`)

| ID | Categoria | Requisito Não Funcional | Especificação / Verificação |
|---|---|---|---|
| `RNF-01` | Desempenho | Tempo de autenticação | Login online concluído em `< 2 s` em rede institucional estável. |
| `RNF-02` | Desempenho | Tempo de leitura óptica | Decodificação de QR Code/Barcode e validação local em `< 1 s`. |
| `RNF-03` | Desempenho | Busca local em acervo amplo | Consultas indexadas no Room sobre `10.000+` patrimônios em `< 100 ms`. |
| `RNF-04` | Desempenho | Sincronização em lote | Envio de lote com 50 coletas em `< 5 s`. |
| `RNF-05` | Desempenho | Tempo de inicialização | Carregamento inicial do app em `< 3 s`. |
| `RNF-06` | Desempenho | Geração local de relatórios | Exportação de PDF/Excel/CSV em `< 10 s` (com timeouts de 300s/360s no `@DownloadClient` para relatórios fotográficos do servidor). |
| `RNF-07` | Desempenho | Consumo de memória | Operação regular abaixo de `150 MB` de RAM com paginação Paging 3. |
| `RNF-08` | Segurança | Criptografia do banco local | Banco SQLite (`inventario_offline_secure.db`, v19) criptografado com **SQLCipher 4.6.1 (AES-256)**. |
| `RNF-09` | Segurança | Proteção de chaves em hardware | Passphrase aleatória de 256 bits gerada por instalação (`SecureRandom`) e armazenada via **Android Keystore** (`SqlCipherKeyManager`). |
| `RNF-10` | Segurança | Proteção de credenciais | Tokens JWT e preferências sensíveis criptografados com `EncryptedSharedPreferences` (`AES256_GCM` / `AES256_SIV`, Google Tink). |
| `RNF-11` | Segurança | Segurança em trânsito | Comunicação via HTTPS/TLS controlada por `network_security_config.xml` (CAs confiáveis do sistema). |
| `RNF-12` | Segurança | Proteção de binário | Build `release` com R8 (`minifyEnabled true`, `shrinkResources true`), `proguard-rules.pro` e sanitização de logs (`LogSanitizer` + `HttpLoggingInterceptor.Level.NONE`). |
| `RNF-13` | Segurança | Proteção contra extração | `android:allowBackup="false"`, `backup_rules.xml` e `data_extraction_rules.xml` bloqueando cópia não criptografada. |
| `RNF-14` | Segurança | Trilha de auditoria | Registro local de auditoria em `LogColetaEntity`, `HistoricoScanEntity` e `AuditService`. |
| `RNF-15` | Confiabilidade | Disponibilidade offline | 100% das operações de coleta disponíveis sem acesso à rede (offline-first). |
| `RNF-16` | Confiabilidade | Integridade de migrações | `15` migrações explícitas (`v4 -> v19`) sem `fallbackToDestructiveMigration()`, prevenindo perda silenciosa de coletas. |
| `RNF-17` | Confiabilidade | Tolerância a falhas e reenvio | Backoff exponencial no WorkManager, fallback individual e idempotência por `clienteUuid`. |
| `RNF-18` | Confiabilidade | Recuperação de Keystore | Tratamento global em `InventarioMobileApplication` encaminhando falhas de Keystore à `KeystoreRecoveryActivity`. |
| `RNF-19` | Usabilidade | Padrão visual | Interface baseada em **Material Design 3** em Português (BR). |
| `RNF-20` | Usabilidade | Feedback operacional | Confirmação visual, sonora e tátil imediata na leitura óptica e registro de divergência. |
| `RNF-21` | Usabilidade | Ergonomia em campo | Orientação retrato (`portrait`) padronizada e ajuste automático de teclado (`adjustResize`). |
| `RNF-22` | Compatibilidade | Versões Android | Compatível com `minSdk 23` (Android 6.0) até `targetSdk 34` / `compileSdk 34` (Android 14). |
| `RNF-23` | Compatibilidade | Hardware mínimo | Dispositivos ARM64 / x86_64 com câmera traseira e mínimo de `2 GB` de RAM. |
| `RNF-24` | Manutenibilidade | Arquitetura desacoplada | Clean Architecture + MVVM + Dagger Hilt `2.48` com `346` arquivos Kotlin em `src/main` (`60.621` linhas) e `181` arquivos XML. |
| `RNF-25` | Manutenibilidade | Qualidade e testes | Suíte de `50` arquivos de teste (`46` unitários + `4` instrumentados) com JUnit 4, Kotest, jqwik (Property-Based Testing) e MockK. |
| `RNF-26` | Conformidade Legal | Normas patrimoniais federais | Atendimento à **IN SEDAP nº 205/1988** e ao **Decreto nº 12.785/2025** (inventário e classificação de bens móveis). |
| `RNF-27` | Conformidade Legal | Propriedade intelectual | Documentação estruturada conforme **Lei nº 9.609/1998** e **IN INPI/PR nº 099/2019** (guarda com hash `SHA-512`). |
| `RNF-28` | Portabilidade | Independência de IP fixo | Configuração dinâmica do endpoint do servidor sem recompilação de APK (`ServerConfigManager`). |

---

## 11. Diagramas UML e Arquiteturais

### 11.1 Diagrama de Casos de Uso (UML)

O diagrama abaixo representa os atores do ecossistema **SIHCP Mobile** (com herança hierárquica de perfis RBAC: `Consulta -> Coletor -> Supervisor -> Administrador`) e os casos de uso disponíveis no aplicativo, bem como a interação com o ator externo `Servidor SIHCP`.

<!-- DIAGRAM: 01_casos_de_uso.png | Figura 1 — Diagrama de Casos de Uso (UML) do SIHCP Mobile com perfis RBAC -->

```mermaid
flowchart LR
    CONS(["Consulta"])
    COL(["Coletor"])
    SUP(["Supervisor"])
    ADM(["Administrador"])
    SRV(["Servidor SIHCP"])

    CONS --- UC_AUTH(("Autenticar\nJWT / Biometria / PIN"))
    CONS --- UC_DASH(("Consultar Dashboard\ne Inventário"))
    CONS --- UC_BUSCA(("Busca Rápida /\nFiltros / Voz"))

    COL --- UC_COL(("Coletar Patrimônio\nQR / Barcode / Manual /\nDescrição / Sem Etiqueta"))
    COL --- UC_DIV(("Detectar Divergência\ne Anexar Foto"))
    COL --- UC_SYNC(("Sincronizar Coletas\nOffline / Batch"))

    SUP --- UC_LIVE(("Monitorar Coletas\nao Vivo WebSocket"))
    SUP --- UC_EXP(("Exportar Relatórios\nPDF / Excel / CSV /\nFotográfico"))

    ADM --- UC_CFG(("Configurar Servidor\ne Diagnóstico de Rede"))

    UC_COL -. "«include»" .-> UC_DIV
    UC_SYNC --- SRV
    UC_LIVE --- SRV
    UC_AUTH --- SRV
```

### 11.2 Diagrama de Arquitetura em Camadas (Clean Architecture + MVVM + Hilt)

<!-- DIAGRAM: 02_arquitetura_camadas.png | Figura 2 — Arquitetura em Camadas (Clean Architecture + MVVM + Hilt) da base v2.29.8 -->

```mermaid
flowchart TB
    subgraph PRES["Camada de Apresentação (26 Activities · 8 Fragments · 22 ViewModels)"]
        UI["Activities / Fragments (@AndroidEntryPoint)"]
        VM["ViewModels (@HiltViewModel + StateFlow)"]
        MAP_UI["DashboardUiMapper · ColetaShortcutNavigator · Adapters Paging 3"]
    end

    subgraph DOM["Camada de Domínio (Kotlin Puro)"]
        UC["34 UseCases (RegistrarColeta, SincronizarColetasPendentes, GerarRelatorio...)"]
        MOD["27 Domain Models + ColetaValidator"]
        REPO_IF["11 Repository Interfaces"]
    end

    subgraph DATA["Camada de Dados e Persistência"]
        REPO["14 Repository Implementations (Offline-First)"]
        ROOM["Room v19 + SQLCipher 4.6.1 (10 Entidades · 11 DAOs · 15 Migrações)"]
        RETRO["11 Retrofit APIs + WebSocket (/ws-coletas-live)"]
        EXP["PdfGenerator (iText 7) · ExcelGenerator · CsvGenerator"]
    end

    subgraph INFRA["Infraestrutura, Segurança e Background (13 Módulos Hilt)"]
        WORK["2 Workers: ColetaSyncWorker · PhotoSyncWorker"]
        SEC["5 Security: SqlCipherKeyManager · KeystoreRecovery · Biometric · PIN · LogSanitizer"]
        NET["7 Network + 4 Sync: RefreshTokenInterceptor · OfflineFallback · SyncScheduler"]
    end

    UI --> VM --> UC --> REPO_IF -.-> REPO
    REPO --> ROOM
    REPO --> RETRO
    REPO --> EXP
    WORK --> UC
    SEC --> ROOM
    NET --> RETRO
```

### 11.3 Diagrama de Sequência — Coleta Offline-First e Sincronização Resiliente

<!-- DIAGRAM: 03_sequencia_coleta_sync.png | Figura 3 — Diagrama de Sequência: Coleta em Campo (Offline-First) e Sincronização Batch com Fallback -->

```mermaid
sequenceDiagram
    actor Coletor
    participant UI as Scanner / UI
    participant UC as RegistrarColetaUseCase
    participant DB as Room + SQLCipher (v19)
    participant WK as ColetaSyncWorker
    participant API as Servidor SIHCP (REST)

    Coletor->>UI: Lê QR Code / Informa tombamento
    UI->>UC: registrar(numero, salaId, estado, foto, forcarColeta)
    UC->>DB: Verifica duplicidade local e compara sala de origem
    DB-->>UC: Resultado da validação + flag divergencia
    UC->>DB: Salva ColetaEntity (clienteUuid, sincronizado=false)
    DB-->>UI: Confirmação local imediata (< 1s)
    UI-->>Coletor: Feedback visual + som + vibração

    Note over WK,API: Quando há rede disponível (WorkManager / Sync manual)
    WK->>DB: Busca coletas pendentes (sincronizado=false)
    DB-->>WK: Lote de coletas com clienteUuid
    WK->>API: POST /api/mobile/coletas/batch (Bearer JWT)
    alt Lote aceito (HTTP 200)
        API-->>WK: Lista de IDs sincronizados (idempotente)
        WK->>DB: Marca sincronizado=true + atualiza timestamp
    else Falha parcial no lote
        WK->>API: Fallback individual POST /api/mobile/coletas
        API-->>WK: Confirmação por item ou erro recuperável (backoff)
    end
```

### 11.4 Diagrama de Estados — Ciclo de Vida de uma Coleta Local (`ColetaEntity`)

<!-- DIAGRAM: 04_estados_coleta.png | Figura 4 — Diagrama de Estados: Ciclo de Vida de uma Coleta Local (ColetaEntity) -->

```mermaid
stateDiagram-v2
    [*] --> Capturada : Scan QR / Manual / Descrição / Sem Etiqueta
    Capturada --> Validada : Patrimônio válido e sem duplicata
    Capturada --> Divergente : Sala ou estado diferente do cadastro
    Capturada --> PendenteLocal : Forçar coleta offline (forcarColeta=true)
    Validada --> PendenteLocal : Salva no Room (sincronizado=false, clienteUuid)
    Divergente --> PendenteLocal : Salva com flag divergencia=true
    PendenteLocal --> EmSincronizacao : ColetaSyncWorker / Sync Manual
    EmSincronizacao --> Sincronizada : HTTP 200 (Batch ou Individual)
    EmSincronizacao --> ErroRecuperavel : Timeout / Sem rede / HTTP 5xx
    ErroRecuperavel --> EmSincronizacao : Backoff exponencial / Reenvio manual
    Sincronizada --> RemovidaNoServidor : Excluída no Desktop/Web
    RemovidaNoServidor --> [*] : Limpeza automática no próximo sync
    Sincronizada --> [*]
```

### 11.5 Diagrama Entidade-Relacionamento (DER) — Banco Local Room v19

O banco local `inventario_offline_secure.db` (versão `19`, criptografado com SQLCipher `4.6.1`) mantém `10` entidades Room e `11` DAOs ativos:

<!-- DIAGRAM: 05_der_banco_room.png | Figura 5 — Diagrama Entidade-Relacionamento (DER) do Banco Local Room v19 (SQLCipher) -->

```mermaid
erDiagram
    SALA ||--o{ PATRIMONIO : "abriga (idSala)"
    RESPONSAVEL ||--o{ PATRIMONIO : "responde (idResponsavel)"
    PATRIMONIO ||--o{ COLETA : "inventariado em"
    SALA ||--o{ COLETA : "encontrado em (idSala)"
    COLETA ||--o{ LOG_COLETA : "audita"
    SINCRONIZACAO ||--o{ SYNC_LOG : "registra"

    PATRIMONIO {
        long id PK
        string numero UK
        string descricao
        string marca
        int idSala FK
        int idResponsavel FK
        boolean coletado
    }
    SALA {
        int id PK
        string nome
        string codigo
        string setor
    }
    RESPONSAVEL {
        int id PK
        string nome
        string matricula
    }
    COLETA {
        long id PK
        string clienteUuid UK
        long idPatrimonio FK
        int idSala FK
        string estadoConservacao
        boolean divergencia
        boolean semEtiqueta
        boolean sincronizado
        long dataColeta
    }
    SINCRONIZACAO {
        long id PK
        string tipo
        string status
        int totalItens
        long dataInicio
    }
    SYNC_LOG {
        long id PK
        long sincronizacaoId FK
        string nivel
        string mensagem
    }
    LOG_COLETA {
        long id PK
        long coletaId FK
        string acao
        long timestamp
    }
    HISTORICO_SCAN {
        long id PK
        string codigo
        string tipoScan
        long dataHora
    }
    FOTO_REFERENCIA {
        long id PK
        string descricao
        string caminhoLocal
    }
    SUGESTAO_DESCRICAO {
        long id PK
        string descricao
        int frequencia
    }
```

### 11.6 Diagrama de Implantação e Integração do Ecossistema SIHCP

<!-- DIAGRAM: 06_implantacao_ecossistema.png | Figura 6 — Diagrama de Implantação e Integração do Ecossistema SIHCP (Mobile, Servidor, PostgreSQL e Desktop) -->

```mermaid
flowchart LR
    subgraph MOB["Dispositivo Android (SIHCP Mobile v2.29.8)"]
        APP["APK Assinado (R8 + ProGuard)"]
        SQLC["Room v19 + SQLCipher (AES-256)"]
        KS["Android Keystore + EncryptedPrefs"]
        WM["WorkManager (ColetaSync / PhotoSync)"]
        APP --- SQLC
        APP --- KS
        APP --- WM
    end

    subgraph SRV["Servidor Institucional IFMT (sihcp-server)"]
        API["Spring Boot REST API (/api/mobile)"]
        WS["WebSocket Broker (/ws-coletas-live)"]
        AUTH["JWT + RBAC Security Filter"]
        API --- AUTH
        WS --- AUTH
    end

    subgraph DB["Persistência Central"]
        PG[("PostgreSQL\nsispatrimonio")]
        FS[("Storage de Fotos\n(Multipart)")]
    end

    subgraph DESK["Estação Patrimonial"]
        SWING["SIHCP Desktop (Java Swing)"]
    end

    MOB <-->|"HTTPS / TLS + JWT"| API
    MOB <-->|"WSS / WebSocket"| WS
    API <-->|"JPA / JDBC"| PG
    API <--> FS
    SWING <-->|"JDBC"| PG
```

---

## 12. Histórico de Versões Recentes

### v2.29.8 (03/06/2026 – 13/11/2026 — Build 84) — Coleta Forçada Offline & Limpeza Completa de Código Inutilizado
- **Coleta forçada em modo offline (`forcarColeta`):** `ColetaRepositoryImpl`, `RegistrarColetaUseCase`, `ManualCollectionActivity`/`ViewModel` e `ScannerActivity`/`ViewModel` passaram a honrar a decisão explícita do usuário de forçar coleta de etiqueta duplicada mesmo quando offline.
- **Saneamento completo da base de código Android:** remoção segura de **181 arquivos inutilizados/redundantes** (em três varreduras: 43 arquivos `.old`/`.disabled`/placeholders/`Validation*`/legados e 15 layouts órfãos na 1ª etapa; 89 classes Kotlin e 11 XMLs na 2ª etapa; 12 classes Kotlin mortas + bindings DI, consolidação do pacote duplicado `util/` em `utils/`, 20 recursos XML órfãos em `res/drawable`/`res/anim` e 5 testes de classes removidas na 3ª etapa), além de 19 diretórios vazios e entradas mortas no `AndroidManifest.xml`, mantendo o código 100% enxuto para geração do hash INPI e com compilação Gradle verificada.

### v2.29.7 (29–31/05/2026 — Build 83) — Monitor Live em Release, Atalhos na Câmera, Dashboard Redesign e Divergências
- **Correção de registro de divergências (Build #028/#029):** `ColetaSyncWorker` (`SincronizarColetasPendentesUseCase`) e `ColetaRepositoryImpl` enviam os valores reais de `divergencia` e `motivoDivergencia` (servidor recalcula em `MobileColetaService`).
- **Dashboard Redesign (Build #027):** lógica extraída para `DashboardUiMapper` (puro e testável, coberto por 106 testes com jqwik), `DashboardPresentationModels.kt` e `fragment_dashboard.xml` redesenhado.
- **Atalhos de Coleta Rápida na Câmera ao Vivo (Build #025/#026):** faixa em estilo *pill* (*Sem etiqueta / Manual / Descrição*) na `CustomCaptureActivity` e `ScannerActivity` via `ColetaShortcutNavigator`.
- **Fix Monitor ao Vivo em Release:** `proguard-rules.pro` preserva `com.inventario.mobile.data.realtime.**` (`ColetaEvento`), evitando ofuscação pelo R8 na desserialização Gson do WebSocket.

### v2.29.6 — Monitor ao Vivo de Coletas (WebSocket)
- Cliente `RealtimeColetasManager` conectado a `/ws-coletas-live` + `LiveColetaMonitorViewModel` e `CollectionViewActivity` em modo monitor ao vivo.
- Troca de câmera no scanner, feedback sonoro sutil no monitor live, correção de vibração (DND/silencioso), campo responsável na coleta manual, coleta direta nos detalhes e proteção contra duplicata.
- Requer servidor `sihcp-server` `2.9.0+`.

### v2.29.5 (22/05/2026) — Configuração inicial + híbrido online/offline

**Novidades:**
- 🆕 Tela de Configuração Inicial do servidor
- 🆕 Solução híbrida online/offline para coletas excluídas
- 🆕 Limpeza automática de coletas excluídas no servidor durante sync

**Correções:**
- 🐛 Coleta excluída no servidor agora pode ser recoletada (online)
- 🐛 Bug de fechamento de classe no `PreferencesManager`

### v2.29.3 (18/05/2026)

- Correção de timeout no download do relatório fotográfico
- Fix em fotos não anexadas
- Process death + foto perdida ao retornar da câmera
- UPSERT no cadastro de coletas

### v2.29.2 (15/05/2026)

- Flash do scanner funcional

### v2.29.1 (14/05/2026)

- Fix câmera em loop

### v2.29.0 (14/05/2026)

- Fix câmera scan rápido
- Câmera frontal opcional para coleta rápida

### v2.28.0 (13/05/2026)

- Top Coletores no dashboard
- Setores Pendentes
- Projeção de Término do inventário
- Relatório Fotográfico em PDF + Excel
- Câmera persistente, vibração instantânea
- Relatório por sala onde foi ENCONTRADO

### v2.21.0-security (maio/2026)

- Hardening de segurança
- Refresh token automático
- LogSanitizer para builds release
- Rate limiting de login

---

## 13. Documentação Relacionada

### Manuais por Público

- [`docs/manuais/MANUAL_COLETOR.md`](../docs/manuais/MANUAL_COLETOR.md) — Coletor em campo
- [`docs/manuais/MANUAL_ADMINISTRADOR.md`](../docs/manuais/MANUAL_ADMINISTRADOR.md) — TI / Servidor
- [`docs/manuais/MANUAL_OPERADOR.md`](../docs/manuais/MANUAL_OPERADOR.md) — Desktop Swing

### Documentação Técnica

- [`docs/GUIA_MOBILE.md`](../docs/GUIA_MOBILE.md) — Arquitetura mobile completa
- [`docs/GUIA_FUNCIONALIDADES.md`](../docs/GUIA_FUNCIONALIDADES.md) — Features detalhadas
- [`docs/HISTORICO_CORRECOES.md`](../docs/HISTORICO_CORRECOES.md) — Histórico de bugs corrigidos

### Steering Rules (.kiro/steering/)

- `clean-architecture.md` — Padrão arquitetural obrigatório
- `endpoints-nao-alterar.md` — Endpoints críticos que não devem ser modificados
- `security-roles.md` — Matriz de permissões por endpoint
- `sync-improvements-summary.md` — Sincronização avançada
- `database-verification.md` — Como verificar estrutura do banco

### Documentos Específicos da v2.29.5

- [`CONFIGURACAO_INICIAL_IP_SERVIDOR.md`](CONFIGURACAO_INICIAL_IP_SERVIDOR.md) — Tela de setup
- [`CORRECAO_COLETA_EXCLUIDA_V2.29.5_HIBRIDA.md`](CORRECAO_COLETA_EXCLUIDA_V2.29.5_HIBRIDA.md) — Solução híbrida
- [`CORRECAO_COLETA_EXCLUIDA_V2.29.4.md`](CORRECAO_COLETA_EXCLUIDA_V2.29.4.md) — Iteração anterior
- [`PROBLEMA_COLETA_EXCLUIDA_AINDA_DETECTADA.md`](PROBLEMA_COLETA_EXCLUIDA_AINDA_DETECTADA.md) — Análise inicial

### Build History

- [`BUILD_HISTORY.md`](../BUILD_HISTORY.md) (raiz) — Histórico recente de builds
- [`docs/historico_e_reunioes/BUILD_HISTORY.md`](../docs/historico_e_reunioes/BUILD_HISTORY.md) — Histórico antigo (v2.28.0 e anteriores)

---

## 📌 Notas Finais

Esta documentação consolida o estado do app na versão `2.29.8` (Build `84`, `13/11/2026`), revisada documentalmente em `13/11/2026`. Para detalhes de builds individuais, consulte o [`BUILD_HISTORY.md`](../BUILD_HISTORY.md).

**Mantido por:** Equipe de Desenvolvimento SIHCP  
**Documentação de Registro INPI:** [`REGISTRO_SOFTWARE_SIHCP_MOBILE/`](../REGISTRO_SOFTWARE_SIHCP_MOBILE/00_LEIA_ME_GUIA_REGISTRO_INPI.md)
