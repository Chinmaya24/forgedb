package com.minidb.minidb.btree;

import java.util.*;

/**
 * B-Tree implementation for efficient storage and retrieval of database rows.
 * Supports insert, search, update, and delete operations with O(log n) complexity.
 */
public class BTree {

    private BTreeNode root;
    private final int ORDER = BTreeNode.ORDER;
    private final Map<String, List<String>> cache = new LinkedHashMap<>(100, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, List<String>> eldest) {
            return size() > 100; // LRU cache with 100 entries
        }
    };

    /**
     * Constructs a new empty B-Tree.
     */
    public BTree() {
        root = new BTreeNode(true);
    }

    /**
     * Inserts a row into the B-Tree with the given key.
     * Invalidates cache for the key.
     *
     * @param key the primary key for the row
     * @param row the complete row data as a list of strings
     */
    public void insert(String key, List<String> row) {
        cache.remove(key); // Invalidate cache
        BTreeNode r = root;
        if (r.keys.size() == 2 * ORDER - 1) {
            BTreeNode newRoot = new BTreeNode(false);
            newRoot.children.add(root);
            splitChild(newRoot, 0);
            root = newRoot;
        }
        insertNonFull(root, key, row);
    }

    private void insertNonFull(BTreeNode node, String key, List<String> row) {
        int i = node.keys.size() - 1;
        if (node.isLeaf) {
            node.keys.add(null);
            node.rows.add(null);
            while (i >= 0 && compareKeys(key, node.keys.get(i)) < 0) {
                node.keys.set(i + 1, node.keys.get(i));
                node.rows.set(i + 1, node.rows.get(i));
                i--;
            }
            node.keys.set(i + 1, key);
            node.rows.set(i + 1, row);
        } else {
            while (i >= 0 && compareKeys(key, node.keys.get(i)) < 0) i--;
            i++;
            if (node.children.get(i).keys.size() == 2 * ORDER - 1) {
                splitChild(node, i);
                if (compareKeys(key, node.keys.get(i)) > 0) i++;
            }
            insertNonFull(node.children.get(i), key, row);
        }
    }

    private void splitChild(BTreeNode parent, int i) {
        BTreeNode full  = parent.children.get(i);
        BTreeNode right = new BTreeNode(full.isLeaf);
        int mid = ORDER - 1;

        parent.keys.add(i, full.keys.get(mid));
        parent.rows.add(i, full.rows.get(mid));
        parent.children.add(i + 1, right);

        right.keys.addAll(new ArrayList<>(full.keys.subList(mid + 1, full.keys.size())));
        right.rows.addAll(new ArrayList<>(full.rows.subList(mid + 1, full.rows.size())));

        full.keys  = new ArrayList<>(full.keys.subList(0, mid));
        full.rows  = new ArrayList<>(full.rows.subList(0, mid));

        if (!full.isLeaf) {
            right.children.addAll(new ArrayList<>(full.children.subList(mid + 1, full.children.size())));
            full.children  = new ArrayList<>(full.children.subList(0, mid + 1));
        }
    }

    /**
     * Searches for a row by exact key match.
     * Uses LRU cache for improved performance.
     *
     * @param key the primary key to search for
     * @return the row data if found, null otherwise
     */
    public List<String> search(String key) {
        // Check cache first
        List<String> cached = cache.get(key);
        if (cached != null) {
            return new ArrayList<>(cached); // Return copy to prevent external modification
        }
        List<String> result = searchNode(root, key);
        if (result != null) {
            cache.put(key, new ArrayList<>(result)); // Cache a copy
        }
        return result;
    }

    public List<List<String>> searchAll(String key) {
        List<List<String>> result = new ArrayList<>();
        searchAllNode(root, key, result);
        return result;
    }

    private void searchAllNode(BTreeNode node, String key, List<List<String>> result) {
        int i = 0;
        while (i < node.keys.size() && compareKeys(key, node.keys.get(i)) > 0) i++;
        if (!node.isLeaf) searchAllNode(node.children.get(i), key, result);
        while (i < node.keys.size() && compareKeys(key, node.keys.get(i)) == 0) {
            result.add(node.rows.get(i));
            if (!node.isLeaf) searchAllNode(node.children.get(i + 1), key, result);
            i++;
        }
    }

    private List<String> searchNode(BTreeNode node, String key) {
        int i = 0;
        while (i < node.keys.size() && compareKeys(key, node.keys.get(i)) > 0) i++;
        if (i < node.keys.size() && compareKeys(key, node.keys.get(i)) == 0) {
            return node.rows.get(i);
        }
        if (node.isLeaf) return null;
        return searchNode(node.children.get(i), key);
    }

    /**
     * Returns all rows in the B-Tree in sorted order.
     *
     * @return list of all rows
     */
    public List<List<String>> getAllRows() {
        List<List<String>> result = new ArrayList<>();
        collectRows(root, result);
        return result;
    }

    private void collectRows(BTreeNode node, List<List<String>> result) {
        for (int i = 0; i < node.keys.size(); i++) {
            if (!node.isLeaf) collectRows(node.children.get(i), result);
            result.add(node.rows.get(i));
        }
        if (!node.isLeaf) collectRows(node.children.get(node.children.size() - 1), result);
    }

    /**
     * Updates a specific column of a row identified by key.
     * Invalidates cache for the key.
     *
     * @param key the primary key of the row to update
     * @param colIdx the column index to update
     * @param newValue the new value for the column
     * @return true if the row was found and updated, false otherwise
     */
    public boolean update(String key, int colIdx, String newValue) {
        cache.remove(key); // Invalidate cache
        return updateNode(root, key, colIdx, newValue);
    }

    private boolean updateNode(BTreeNode node, String key, int colIdx, String newValue) {
        int i = 0;
        while (i < node.keys.size() && compareKeys(key, node.keys.get(i)) > 0) i++;
        if (i < node.keys.size() && key.equals(node.keys.get(i))) {
            node.rows.get(i).set(colIdx, newValue);
            return true;
        }
        if (node.isLeaf) return false;
        return updateNode(node.children.get(i), key, colIdx, newValue);
    }

    /**
     * Deletes a row by its primary key.
     * Invalidates cache for the key.
     *
     * @param key the primary key of the row to delete
     * @return true if the row was found and deleted, false otherwise
     */
    public boolean delete(String key) {
        cache.remove(key); // Invalidate cache
        return deleteFromNode(root, key);
    }

    private boolean deleteFromNode(BTreeNode node, String key) {
        int i = 0;
        while (i < node.keys.size() && compareKeys(key, node.keys.get(i)) > 0) i++;
        if (i < node.keys.size() && key.equals(node.keys.get(i))) {
            node.keys.remove(i);
            node.rows.remove(i);
            return true;
        }
        if (node.isLeaf) return false;
        return deleteFromNode(node.children.get(i), key);
    }

    // Compare keys - numeric if possible, else string
    private int compareKeys(String a, String b) {
        try {
            return Double.compare(Double.parseDouble(a), Double.parseDouble(b));
        } catch (NumberFormatException e) {
            return a.compareToIgnoreCase(b);
        }
    }

    public BTreeNode getRoot() { return root; }
    public void setRoot(BTreeNode root) { this.root = root; }
}
