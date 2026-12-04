-- Oracle 18c SQL*Plus / SQLcl, after migrations 02 and 03 and before reopening signup.
-- Back up the schema and stop all writers. Oracle commits table creation implicitly.
-- Re-running this script adds only missing SHA-256 claims and leaves member/content rows intact.
-- Recycled IDs already attached to existing accounts need separate ownership review.
WHENEVER SQLERROR EXIT FAILURE ROLLBACK
DECLARE
    existing_table NUMBER;
BEGIN
    SELECT COUNT(*) INTO existing_table FROM user_tables WHERE table_name = 'OUTVEN_MEMBER_ID_CLAIM';
    IF existing_table = 0 THEN
        EXECUTE IMMEDIATE 'CREATE TABLE outven_member_id_claim (id_digest VARCHAR2(64 CHAR) PRIMARY KEY)';
    END IF;
END;
/

DECLARE
    -- Older dumps and runtime schemas use different table/column names.
    -- If both exist, preserve the IDs found in either source.
    PROCEDURE claim_ids(p_table VARCHAR2, p_column VARCHAR2,
                        p_old_table VARCHAR2 DEFAULT NULL, p_old_column VARCHAR2 DEFAULT NULL) IS
        sources NUMBER := 0;
    BEGIN
        FOR source IN (
            SELECT table_name, column_name FROM user_tab_columns
            WHERE table_name IN (p_table, p_old_table)
              AND column_name IN (p_column, p_old_column)
        ) LOOP
            sources := sources + 1;
            EXECUTE IMMEDIATE
                'MERGE INTO outven_member_id_claim target USING (SELECT DISTINCT ' ||
                'LOWER(RAWTOHEX(STANDARD_HASH(UTL_I18N.STRING_TO_RAW(' || source.column_name ||
                ', ''AL32UTF8''), ''SHA256''))) AS id_digest FROM ' || source.table_name ||
                ' WHERE ' || source.column_name || ' IS NOT NULL) used_ids ' ||
                'ON (target.id_digest = used_ids.id_digest) WHEN NOT MATCHED THEN ' ||
                'INSERT (id_digest) VALUES (used_ids.id_digest)';
        END LOOP;
        IF sources = 0 THEN
            RAISE_APPLICATION_ERROR(-20014, 'No known author ID column for ' || p_table || '.' || p_column);
        END IF;
    END;
BEGIN
    claim_ids('MEMBER', 'MEMBERID');
    claim_ids('BOARD', 'MEMBERID');
    claim_ids('BOARD_COMMENT', 'MEMBER_ID');
    claim_ids('BOARDREPORT', 'REPORTER_ID', NULL, 'REPORTERID');
    claim_ids('RECOMMEND', 'MEMBER_ID');
    claim_ids('COMMENTRECOMMEND', 'MEMBERID', 'COMMENT_RECOMMEND', 'MEMBER_ID');
    claim_ids('CHAMPION_COMMENT', 'MEMBER_ID');
    claim_ids('SKIN_COMMENT', 'MEMBER_ID', 'SKINCOMMENT');
    claim_ids('JOIN_COMSKIN', 'MEMBER_ID');
    claim_ids('CHAMPIONRATE', 'MEMBER_ID', NULL, 'MEMBERID');
    claim_ids('CHAMPSKINRATE', 'MEMBER_ID', NULL, 'MEMBERID');
    COMMIT;
END;
/
