package com.enterprise.groupmanagement.dao;

import com.enterprise.groupmanagement.model.Chain;
import com.enterprise.groupmanagement.util.ChainLinkedToBrandException;
import com.enterprise.groupmanagement.util.ChainNotFoundException;
import com.enterprise.groupmanagement.util.DuplicateCompanyInGroupException;
import com.enterprise.groupmanagement.util.DuplicateGstnException;
import com.enterprise.groupmanagement.util.PageResult;

import java.sql.SQLException;

/**
 * ChainDAO
 * ------------------------------------------------------------
 * Data-access contract for the {@code chain} table. The Servlet /
 * Service layer (Module 3) will code against this interface, never
 * against ChainDAOImpl directly - this is the DAO pattern: it lets
 * the JDBC implementation be swapped out (e.g. for a mocked DAO in
 * unit tests) without touching any calling code.
 *
 * All list-returning methods are paginated and return a
 * {@link PageResult} so the dashboard can show "Page X of Y" without
 * a separate COUNT(*) round trip.
 */
public interface ChainDAO {

    /**
     * Inserts a new chain row.
     *
     * @throws DuplicateGstnException          if gstn_no already exists anywhere in the system
     * @throws DuplicateCompanyInGroupException if company_name already exists within the same group
     * @throws SQLException                     for any other database error
     */
    void addChain(Chain chain) throws DuplicateGstnException, DuplicateCompanyInGroupException, SQLException;

    /**
     * Updates company_name / gstn_no / group_id on an existing chain.
     * updated_at is refreshed automatically by the DB (ON UPDATE CURRENT_TIMESTAMP).
     *
     * @throws ChainNotFoundException           if chainId does not exist
     * @throws DuplicateGstnException           if the new gstn_no collides with a DIFFERENT chain
     * @throws DuplicateCompanyInGroupException if the new company_name collides within the same group
     */
    void updateChain(Chain chain)
            throws ChainNotFoundException, DuplicateGstnException, DuplicateCompanyInGroupException, SQLException;

    /**
     * Soft-deletes a chain (sets is_active = FALSE). The row is NEVER
     * physically removed.
     *
     * @throws ChainLinkedToBrandException if the chain still has Brand records
     * @throws ChainNotFoundException      if chainId does not exist
     */
    void deleteChain(long chainId) throws ChainLinkedToBrandException, ChainNotFoundException, SQLException;

    /** Returns one page of ALL chains (active + inactive), joined with group_name, sorted as requested. */
    PageResult<Chain> getAllChains(int page, int pageSize, String sortColumn, String sortDirection) throws SQLException;

    /** Returns a single chain by ID (active or inactive), or null if it truly does not exist. */
    Chain getChainById(long chainId) throws SQLException;

    /** Full-text-ish search across company_name, gstn_no, and group_name. */
    PageResult<Chain> searchChain(String keyword, int page, int pageSize) throws SQLException;

    /** Restricts the listing to a single Group. */
    PageResult<Chain> filterByGroup(long groupId, int page, int pageSize) throws SQLException;

    /** Restricts the listing to only Active or only Inactive chains. */
    PageResult<Chain> filterActive(boolean isActive, int page, int pageSize) throws SQLException;
}
