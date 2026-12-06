package com.inventario.sihcp.util;

import com.inventario.sihcp.dao.PatrimonioDAO;
import com.inventario.sihcp.dao.ResponsavelDAO;
import com.inventario.sihcp.dao.SalaDAO;
import com.inventario.sihcp.dao.SetorDAO;
import com.inventario.sihcp.model.Responsavel;
import com.inventario.sihcp.model.Sala;
import com.inventario.sihcp.model.Setor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Resolve, cria e mantém cache em memória de entidades auxiliares ({@link Setor},
 * {@link Sala}, {@link Responsavel}) e pré-carrega {@code numero -> id} de patrimônios
 * durante importações CSV/Excel.
 *
 * <p>Extraído para eliminar ~350 linhas de código duplicado e garantir comportamento
 * idêntico entre {@link ImportacaoCSV} e {@link ImportacaoExcel}.</p>
 */
public final class ImportacaoEntityResolver {

    private static final Logger logger = LoggerFactory.getLogger(ImportacaoEntityResolver.class);

    private final PatrimonioDAO patrimonioDAO;
    private final ResponsavelDAO responsavelDAO;
    private final SalaDAO salaDAO;
    private final SetorDAO setorDAO;

    private final Map<String, Responsavel> cacheResponsaveis = new HashMap<>();
    private final Map<String, Sala> cacheSalas = new HashMap<>();
    private final Map<String, Setor> cacheSetores = new HashMap<>();

    public ImportacaoEntityResolver(
            PatrimonioDAO patrimonioDAO,
            ResponsavelDAO responsavelDAO,
            SalaDAO salaDAO,
            SetorDAO setorDAO) {
        this.patrimonioDAO = patrimonioDAO;
        this.responsavelDAO = responsavelDAO;
        this.salaDAO = salaDAO;
        this.setorDAO = setorDAO;
    }

    public void clearCaches() {
        cacheResponsaveis.clear();
        cacheSalas.clear();
        cacheSetores.clear();
    }

    public int getResponsaveisCacheSize() {
        return cacheResponsaveis.size();
    }

    public int getSalasCacheSize() {
        return cacheSalas.size();
    }

    public int getSetoresCacheSize() {
        return cacheSetores.size();
    }

    public Map<String, Integer> preCarregarPatrimonios(Consumer<String> onInfo) {
        try {
            return patrimonioDAO.buscarTodosNumerosComId();
        } catch (Exception e) {
            logger.warn("Não foi possível pré-carregar patrimônios: {}", e.getMessage());
            notifyInfo(onInfo, "Aviso: não foi possível pré-carregar patrimônios. Usando busca individual.");
            return new HashMap<>();
        }
    }

    public void preCarregarResponsaveis(Consumer<String> onInfo) {
        try {
            for (Responsavel r : responsavelDAO.findAll()) {
                if (r.getNome() != null && !r.getNome().isEmpty()) {
                    cacheResponsaveis.put(r.getNome(), r);
                }
            }
        } catch (Exception e) {
            logger.warn("Não foi possível pré-carregar responsáveis: {}", e.getMessage());
            notifyInfo(onInfo, "Aviso: não foi possível pré-carregar responsáveis.");
        }
    }

    public void preCarregarSalas(Consumer<String> onInfo) {
        try {
            for (Sala s : salaDAO.findAll()) {
                String desc = s.getDescricao();
                if (desc != null && !desc.isEmpty()) {
                    cacheSalas.put(desc, s);
                }
            }
        } catch (Exception e) {
            logger.warn("Não foi possível pré-carregar salas: {}", e.getMessage());
            notifyInfo(onInfo, "Aviso: não foi possível pré-carregar salas.");
        }
    }

    public void preCarregarSetores(Consumer<String> onInfo) {
        try {
            for (Setor s : setorDAO.findAll()) {
                if (s.getNome() != null && !s.getNome().isEmpty()) {
                    cacheSetores.put(s.getNome(), s);
                }
            }
        } catch (Exception e) {
            logger.warn("Não foi possível pré-carregar setores: {}", e.getMessage());
            notifyInfo(onInfo, "Aviso: não foi possível pré-carregar setores.");
        }
    }

    /**
     * Obtém ou cria um responsável na conexão transacional, atualizando seu setor se divergente.
     */
    public Responsavel obterOuCriarResponsavel(
            String nomeCompleto,
            String nomeSetor,
            Connection conn,
            boolean atualizarSetorExistente,
            Consumer<String> onInfo) {
        if (nomeCompleto == null || nomeCompleto.trim().isEmpty()) {
            return null;
        }

        Responsavel responsavel = cacheResponsaveis.get(nomeCompleto);
        if (responsavel == null) {
            try {
                List<Responsavel> encontrados = responsavelDAO.buscarPorNome(nomeCompleto, conn);
                if (!encontrados.isEmpty()) {
                    responsavel = encontrados.get(0);
                    cacheResponsaveis.put(nomeCompleto, responsavel);
                }
            } catch (SQLException e) {
                logger.warn("Erro ao buscar responsável '{}': {}", nomeCompleto, e.getMessage());
                return null;
            }
        }

        if (responsavel != null) {
            if (atualizarSetorExistente && nomeSetor != null && !nomeSetor.trim().isEmpty()) {
                Setor setor = obterOuCriarSetor(nomeSetor, conn);
                if (setor != null && responsavel.getIdSetor() != setor.getId()) {
                    notifyInfo(onInfo, "🔄 Atualizando setor do responsável '" + nomeCompleto + "' para '" + nomeSetor + "'");
                    responsavel.setIdSetor(setor.getId());
                    try {
                        responsavelDAO.update(responsavel, conn);
                    } catch (SQLException e) {
                        logger.warn("Erro ao atualizar setor do responsável '{}': {}", nomeCompleto, e.getMessage());
                        notifyInfo(onInfo, "⚠️ Erro ao atualizar setor do responsável: " + e.getMessage());
                    }
                }
            }
            return responsavel;
        }

        Responsavel novo = new Responsavel();
        novo.setNome(nomeCompleto);
        novo.setAtivo(true);
        if (nomeSetor != null && !nomeSetor.trim().isEmpty()) {
            Setor setor = obterOuCriarSetor(nomeSetor, conn);
            if (setor != null) {
                novo.setIdSetor(setor.getId());
            }
        }

        try {
            responsavelDAO.insert(novo, conn);
            if (novo.getId() > 0) {
                cacheResponsaveis.put(nomeCompleto, novo);
                return novo;
            }
        } catch (SQLException e) {
            logger.warn("Erro ao inserir responsável '{}': {}", nomeCompleto, e.getMessage());
        }
        return null;
    }

    /**
     * Obtém ou cria uma sala na conexão transacional.
     */
    public Sala obterOuCriarSala(String nomeSala, String nomeSetor, Connection conn) {
        if (nomeSala == null || nomeSala.trim().isEmpty()) {
            return null;
        }

        Sala cached = cacheSalas.get(nomeSala);
        if (cached != null) {
            return cached;
        }

        try {
            List<Sala> encontradas = salaDAO.buscarPorFiltro(nomeSala, null, null, null, null, null, true, conn);
            if (!encontradas.isEmpty()) {
                Sala sala = encontradas.get(0);
                cacheSalas.put(nomeSala, sala);
                return sala;
            }
        } catch (SQLException e) {
            logger.warn("Erro ao buscar sala '{}': {}", nomeSala, e.getMessage());
            return null;
        }

        Sala novaSala = new Sala();
        novaSala.setDescricao(nomeSala);
        novaSala.setNumeroSala(ImportacaoPatrimonioNormalizer.extrairNumeroSala(nomeSala));
        novaSala.setAtivo(true);

        if (nomeSetor != null && !nomeSetor.trim().isEmpty()) {
            Setor setor = obterOuCriarSetor(nomeSetor, conn);
            if (setor != null) {
                novaSala.setIdSetor(setor.getId());
            }
        }

        try {
            salaDAO.insert(novaSala, conn);
            cacheSalas.put(nomeSala, novaSala);
            return novaSala;
        } catch (SQLException e) {
            logger.warn("Erro ao inserir sala '{}': {}", nomeSala, e.getMessage());
            return null;
        }
    }

    /**
     * Obtém ou cria um setor por nome exato na conexão transacional.
     */
    public Setor obterOuCriarSetor(String nomeSetor, Connection conn) {
        if (nomeSetor == null || nomeSetor.trim().isEmpty()) {
            return null;
        }

        Setor cached = cacheSetores.get(nomeSetor);
        if (cached != null) {
            return cached;
        }

        try {
            Setor encontrado = setorDAO.buscarPorNome(nomeSetor, conn);
            if (encontrado != null) {
                cacheSetores.put(nomeSetor, encontrado);
                return encontrado;
            }
        } catch (SQLException e) {
            logger.warn("Erro ao buscar setor '{}': {}", nomeSetor, e.getMessage());
        }

        Setor novoSetor = new Setor();
        novoSetor.setNome(ImportacaoPatrimonioNormalizer.truncar(nomeSetor, 255));
        novoSetor.setAtivo(true);

        try {
            setorDAO.insert(novoSetor, conn);
            if (novoSetor.getId() > 0) {
                cacheSetores.put(nomeSetor, novoSetor);
                return novoSetor;
            }
        } catch (SQLException e) {
            logger.warn("Erro ao inserir setor '{}': {}", nomeSetor, e.getMessage());
        }
        return null;
    }

    private static void notifyInfo(Consumer<String> onInfo, String message) {
        if (onInfo != null) {
            onInfo.accept(message);
        }
    }
}
