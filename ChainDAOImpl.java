package com.enterprise.groupmanagement.dao;

import com.enterprise.groupmanagement.model.Chain;
import com.enterprise.groupmanagement.util.ChainLinkedToBrandException;
import com.enterprise.groupmanagement.util.ChainNotFoundException;
import com.enterprise.groupmanagement.util.DBConnection;
import com.enterprise.groupmanagement.util.DuplicateCompanyInGroupException;
import com.enterprise.groupmanagement.util.DuplicateGstnException;
import com.enterprise.groupmanagement.util.PageResult;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * ChainDAOImpl
 * ------------------------------------------------------------
 * JDBC implementation of {@link ChainDAO} using PreparedStatement
 * exclusively (never string-concatenated SQL) to eliminate SQL
 * injection risk.
 *
 * DUPLICATE CHECKING STRATEGY
 * Rather than relying on catching the database's unique-constraint
 * violation (which requires parsing driver-specific, easily-changed
 * error messages/codes), this class runs an explicit SELECT check
 * BEFORE every INSERT/UPDATE and throws a precise, typed exception.
 * The database constraints from schema.sql (uq_chain_gstn,
 * uq_chain_group_company) still exist underneath as a safety net
 * against race conditions between the check and the write.
 *
 * PAGINATION STRATEGY
 * getAllChains / searchChain / filterByGroup / filterActive all
 * delegate to the single private {@link #runPagedQuery} method so
 * the LIMIT/OFFSET/COUNT logic is written and tested in exactly one
 * place.
 */
public class ChainDAOImpl implements ChainDAO {

    /** Base SELECT shared by every listing query - joins in the group name for display. */
    private static final String BASE_SELECT =
            "SELECT c.chain_id, c.group_id, c.company_name, c.gstn_no, c.is_active, " +
            "       c.created_at, c.updated_at, g.group_name " +
            "FROM chain c JOIN group_master g ON c.group_id = g.group_id ";

    private static final String BASE_COUNT =
            "SELECT COUNT(*) FROM chain c JOIN group_master g ON c.group_id = g.group_id ";

    /**
     * Whitelist mapping user-facing sort keys -> actual SQL column
     * expressions. NEVER interpolate a raw client-supplied column
     * name into ORDER BY - that is a classic SQL-injection vector
     * since column names can't be bound as PreparedStatement params.
     */
    private static final Map<String, String> SORTABLE_COLUMNS = new HashMap<>();
    static {
        SORTABLE_COLUMNS.put("chainId", "c.chain_id");
        SORTABLE_COLUMNS.put("companyName", "c.company_name");
        SORTABLE_COLUMNS.put("gstnNo", "c.gstn_no");
        SORTABLE_COLUMNS.put("groupName", "g.group_name");
        SORTABLE_COLUMNS.put("isActive", "c.is_active");
        SORTABLE_COLUMNS.put("createdAt", "c.created_at");
    }

    // ================================================================
    // ADD
    // ================================================================
    @Override
    public void addChain(Chain chain)
            throws DuplicateGstnException, DuplicateCompanyInGroupException, SQLException {

        final String insertSql =
                "INSERT INTO chain (group_id, company_name, gstn_no, is_active) VALUES (?, ?, ?, TRUE)";

        try (Connection conn = DBConnection.getConnection()) {

            if (gstnExists(conn, chain.getGstnNo(), null)) {
                throw new DuplicateGstnException(chain.getGstnNo());
            }
            if (companyExistsInGroup(conn, chain.getGroupId(), chain.getCompanyName(), null)) {
                throw new DuplicateCompanyInGroupException(chain.getCompanyName());
            }

            try (PreparedStatement ps = conn.prepareStatement(insertSql, Statement.RETURN_GENERATED_KEYS)) {
                ps.setLong(1, chain.getGroupId());
                ps.setString(2, chain.getCompanyName());
                ps.setString(3, chain.getGstnNo());
                ps.executeUpdate();

                // Populate the generated primary key back onto the object so the
                // caller (Service/Controller) can immediately redirect to it, e.g.
                // "View Chain #<newId>" or a success message with its ID.
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (keys.next()) {
                        chain.setChainId(keys.getLong(1));
                    }
                }
            }
        }
    }

    // ================================================================
    // UPDATE
    // ================================================================
    @Override
    public void updateChain(Chain chain)
            throws ChainNotFoundException, DuplicateGstnException, DuplicateCompanyInGroupException, SQLException {

        final String updateSql =
                "UPDATE chain SET group_id = ?, company_name = ?, gstn_no = ? WHERE chain_id = ?";
        // Note: updated_at is NOT set here - the column has
        // ON UPDATE CURRENT_TIMESTAMP in schema.sql, so MySQL stamps
        // it automatically on any UPDATE that changes a value.

        try (Connection conn = DBConnection.getConnection()) {

            if (getChainById(chain.getChainId()) == null) {
                throw new ChainNotFoundException(chain.getChainId());
            }
            if (gstnExists(conn, chain.getGstnNo(), chain.getChainId())) {
                throw new DuplicateGstnException(chain.getGstnNo());
            }
            if (companyExistsInGroup(conn, chain.getGroupId(), chain.getCompanyName(), chain.getChainId())) {
                throw new DuplicateCompanyInGroupException(chain.getCompanyName());
            }

            try (PreparedStatement ps = conn.prepareStatement(updateSql)) {
                ps.setLong(1, chain.getGroupId());
                ps.setString(2, chain.getCompanyName());
                ps.setString(3, chain.getGstnNo());
                ps.setLong(4, chain.getChainId());
                ps.executeUpdate();
            }
        }
    }

    // ================================================================
    // DELETE (SOFT)
    // ================================================================
    @Override
    public void deleteChain(long chainId)
            throws ChainLinkedToBrandException, ChainNotFoundException, SQLException {

        final String softDeleteSql = "UPDATE chain SET is_active = FALSE WHERE chain_id = ?";

        try (Connection conn = DBConnection.getConnection()) {

            if (getChainById(chainId) == null) {
                throw new ChainNotFoundException(chainId);
            }
            if (hasLinkedBrands(conn, chainId)) {
                throw new ChainLinkedToBrandException(chainId);
            }

            try (PreparedStatement ps = conn.prepareStatement(softDeleteSql)) {
                ps.setLong(1, chainId);
                ps.executeUpdate();
            }
        }
        // Note: the row is only flipped to is_active = FALSE above.
        // No DELETE statement is ever issued against this table.
    }

    // ================================================================
    // READ - single record
    // ================================================================
    @Override
    public Chain getChainById(long chainId) throws SQLException {
        final String sql = BASE_SELECT + "WHERE c.chain_id = ?";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, chainId);

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapRow(rs);
                }
            }
        }
        return null;
    }

    // ================================================================
    // READ - listing (all, active + inactive)
    // ================================================================
    @Override
    public PageResult<Chain> getAllChains(int page, int pageSize, String sortColumn, String sortDirection)
            throws SQLException {
        return runPagedQuery("", List.of(), page, pageSize, sortColumn, sortDirection);
    }

    // ================================================================
    // SEARCH
    // ================================================================
    @Override
    public PageResult<Chain> searchChain(String keyword, int page, int pageSize) throws SQLException {
        String where = "WHERE (c.company_name LIKE ? OR c.gstn_no LIKE ? OR g.group_name LIKE ?) ";
        String likeKeyword = "%" + keyword + "%";
        List<Object> params = List.of(likeKeyword, likeKeyword, likeKeyword);
        return runPagedQuery(where, params, page, pageSize, "createdAt", "DESC");
    }

    // ================================================================
    // FILTER BY GROUP
    // ================================================================
    @Override
    public PageResult<Chain> filterByGroup(long groupId, int page, int pageSize) throws SQLException {
        String where = "WHERE c.group_id = ? ";
        return runPagedQuery(where, List.of(groupId), page, pageSize, "companyName", "ASC");
    }

    // ================================================================
    // FILTER BY ACTIVE STATUS
    // ================================================================
    @Override
    public PageResult<Chain> filterActive(boolean isActive, int page, int pageSize) throws SQLException {
        String where = "WHERE c.is_active = ? ";
        return runPagedQuery(where, List.of(isActive), page, pageSize, "companyName", "ASC");
    }

    // ================================================================
    // PRIVATE HELPERS
    // ================================================================

    /**
     * Shared engine behind every listing method above. Runs a COUNT(*)
     * query and a LIMIT/OFFSET data query using the same WHERE clause
     * and parameter list, so pagination metadata always matches the
     * actual rows returned.
     *
     * @param whereClause   full "WHERE ..." SQL fragment (may be empty string for no filter),
     *                      must end with a trailing space if non-empty
     * @param whereParams   parameters to bind into whereClause, in order
     * @param page          1-based page number requested by the caller
     * @param pageSize      rows per page
     * @param sortKey       a key from SORTABLE_COLUMNS (falls back to createdAt if unknown/blank)
     * @param sortDirection "ASC" or "DESC" (falls back to DESC if anything else)
     */
    private PageResult<Chain> runPagedQuery(String whereClause, List<Object> whereParams,
                                             int page, int pageSize,
                                             String sortKey, String sortDirection) throws SQLException {

        if (page < 1) {
            page = 1;
        }
        if (pageSize < 1) {
            pageSize = 10;
        }

        String orderByColumn = SORTABLE_COLUMNS.getOrDefault(sortKey, "c.created_at");
        String orderByDirection = "ASC".equalsIgnoreCase(sortDirection) ? "ASC" : "DESC";

        String countSql = BASE_COUNT + whereClause;
        String dataSql = BASE_SELECT + whereClause
                + "ORDER BY " + orderByColumn + " " + orderByDirection + " "
                + "LIMIT ? OFFSET ?";

        long totalRecords;
        List<Chain> chains = new ArrayList<>();

        try (Connection conn = DBConnection.getConnection()) {

            // --- 1. COUNT total matching rows (for pagination metadata) ---
            try (PreparedStatement countPs = conn.prepareStatement(countSql)) {
                bindParams(countPs, whereParams);
                try (ResultSet rs = countPs.executeQuery()) {
                    rs.next();
                    totalRecords = rs.getLong(1);
                }
            }

            // --- 2. Fetch the actual page of rows ---
            try (PreparedStatement dataPs = conn.prepareStatement(dataSql)) {
                int nextIndex = bindParams(dataPs, whereParams);
                dataPs.setInt(nextIndex++, pageSize);
                dataPs.setInt(nextIndex, (page - 1) * pageSize);

                try (ResultSet rs = dataPs.executeQuery()) {
                    while (rs.next()) {
                        chains.add(mapRow(rs));
                    }
                }
            }
        }

        return new PageResult<>(chains, page, pageSize, totalRecords);
    }

    /** Binds a list of Object parameters onto a PreparedStatement in order, starting at index 1.
     *  Returns the next free parameter index (useful for callers appending LIMIT/OFFSET after). */
    private int bindParams(PreparedStatement ps, List<Object> params) throws SQLException {
        int index = 1;
        for (Object param : params) {
            ps.setObject(index++, param);
        }
        return index;
    }

    /** Returns true if another chain (excluding excludeChainId, if given) already uses this GSTN. */
    private boolean gstnExists(Connection conn, String gstnNo, Long excludeChainId) throws SQLException {
        String sql = "SELECT COUNT(*) FROM chain WHERE gstn_no = ?" +
                (excludeChainId != null ? " AND chain_id <> ?" : "");

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, gstnNo);
            if (excludeChainId != null) {
                ps.setLong(2, excludeChainId);
            }
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1) > 0;
            }
        }
    }

    /** Returns true if another chain (excluding excludeChainId, if given) in the SAME
     *  group already uses this company name. */
    private boolean companyExistsInGroup(Connection conn, long groupId, String companyName, Long excludeChainId)
            throws SQLException {
        String sql = "SELECT COUNT(*) FROM chain WHERE group_id = ? AND company_name = ?" +
                (excludeChainId != null ? " AND chain_id <> ?" : "");

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, groupId);
            ps.setString(2, companyName);
            if (excludeChainId != null) {
                ps.setLong(3, excludeChainId);
            }
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1) > 0;
            }
        }
    }

    /**
     * Checks whether the given chain has linked Brand records.
     *
     * The Brand module is out of scope for this Chain Management
     * module, so the {@code brand} table may not exist yet. This
     * method defensively checks the table's existence via
     * DatabaseMetaData first; if it is not there, it returns false
     * (nothing blocks deletion). Once the Brand module creates its
     * table with a chain_id foreign key, this method starts enforcing
     * the rule automatically - no code change required here.
     */
    private boolean hasLinkedBrands(Connection conn, long chainId) throws SQLException {
        DatabaseMetaData metaData = conn.getMetaData();
        boolean brandTableExists;
        try (ResultSet tables = metaData.getTables(conn.getCatalog(), null, "brand", null)) {
            brandTableExists = tables.next();
        }

        if (!brandTableExists) {
            return false;
        }

        String sql = "SELECT COUNT(*) FROM brand WHERE chain_id = ? AND is_active = TRUE";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, chainId);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1) > 0;
            }
        }
    }

    /** Maps the current row of a ResultSet (from BASE_SELECT) to a Chain object. */
    private Chain mapRow(ResultSet rs) throws SQLException {
        Chain chain = new Chain();
        chain.setChainId(rs.getLong("chain_id"));
        chain.setGroupId(rs.getLong("group_id"));
        chain.setCompanyName(rs.getString("company_name"));
        chain.setGstnNo(rs.getString("gstn_no"));
        chain.setActive(rs.getBoolean("is_active"));
        chain.setCreatedAt(rs.getTimestamp("created_at"));
        chain.setUpdatedAt(rs.getTimestamp("updated_at"));
        chain.setGroupName(rs.getString("group_name"));
        return chain;
    }
}
