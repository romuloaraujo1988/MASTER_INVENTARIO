# Comprovante de Resumo Digital Hash — INPI (SIHCP Mobile)

**Data de Geração:** 19/11/2026 11:59:07  
**Programa:** SIHCP Mobile - Sistema de Histórico e Coleta Patrimonial Mobile (`2.29.8 (Build / versionCode 84)`)

## Resumos Digitais Calculados

| Arquivo | Tamanho (bytes) | SHA-512 (Oficial INPI) | SHA-256 |
|---|---:|---|---|
| `SIHCP_Mobile_Documentacao_e_Codigo_Fonte_INPI.pdf` | 554,842 | `afca2f527fd5433a6db3dc0843d6021909be42d246ff2a68a7010f701291c516e0dbfeb167c67efd32ffa69d33f559bcaf1215da8fb8d829aa92b3d9508a625a` | `ae2287f966f147332e54af91ccf551c4b70882c79b6cdac50ca07033c657abbc` |
| `SIHCP_Mobile_Codigo_Fonte_Completo_INPI.zip` | 2,146,662 | `e2f1ef79194c77a4c442ff802baba39df9695e9a7e632fac0d25965f326f6d337c9df1bad5c2aad55b49b5835a4f6321edf8cf075fe0280972e2f4702961ef6b` | `c0bbdb807d24804d38b735b098e2fe7a1c25b7d230c369291f9dd8469d8efceb` |

## Conferência no Windows PowerShell

```powershell
Get-FileHash -Algorithm SHA512 "SIHCP_Mobile_Documentacao_e_Codigo_Fonte_INPI.pdf"
Get-FileHash -Algorithm SHA512 "SIHCP_Mobile_Codigo_Fonte_Completo_INPI.zip"
```

> **Regra de Ouro da Guarda Legal:** nunca altere ou gere novamente o arquivo cujo hash SHA-512 foi protocolado no INPI, pois qualquer alteração de 1 único bit muda completamente o resumo digital.
