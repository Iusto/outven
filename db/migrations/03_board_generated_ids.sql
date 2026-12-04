-- Run after 02 with the application and all other schema writers stopped.
-- Oracle commits DDL implicitly. Back up the schema first.
-- Run as the owner. Existing rows and native identity columns are preserved.
WHENEVER SQLERROR EXIT FAILURE ROLLBACK
DECLARE
    PROCEDURE ensure_sequence(p_table VARCHAR2, p_column VARCHAR2, p_sequence VARCHAR2) IS
        max_id NUMBER;
        increment_size NUMBER;
        next_id NUMBER;
    BEGIN
        EXECUTE IMMEDIATE 'SELECT GREATEST(NVL(MAX(' || p_column || '),0),0) FROM ' || p_table INTO max_id;
        BEGIN
            SELECT increment_by INTO increment_size FROM user_sequences WHERE sequence_name = p_sequence;
        EXCEPTION WHEN NO_DATA_FOUND THEN
            EXECUTE IMMEDIATE 'CREATE SEQUENCE ' || p_sequence || ' START WITH ' ||
                TO_CHAR(max_id + 1, 'TM9') || ' INCREMENT BY 1 NOCYCLE';
            RETURN;
        END;
        IF increment_size <> 1 THEN
            raise_application_error(-20011, 'Review increment of ' || p_sequence || ' before continuing.');
        END IF;
        EXECUTE IMMEDIATE 'SELECT ' || p_sequence || '.NEXTVAL FROM dual' INTO next_id;
        IF next_id <= max_id THEN
            raise_application_error(-20012, 'Align ' || p_sequence || ' above existing IDs before continuing.');
        END IF;
    END;

    PROCEDURE add_id_default(p_table VARCHAR2, p_column VARCHAR2, p_sequence VARCHAR2) IS
        native_identity VARCHAR2(3);
        existing_default VARCHAR2(32767);
        trigger_count NUMBER;
    BEGIN
        SELECT identity_column, data_default INTO native_identity, existing_default FROM user_tab_columns
         WHERE table_name = p_table AND column_name = p_column;
        IF native_identity = 'YES' OR (existing_default IS NOT NULL AND UPPER(TRIM(existing_default)) <> 'NULL') THEN
            RETURN;
        END IF;
        SELECT COUNT(*) INTO trigger_count FROM user_triggers WHERE table_name = p_table
          AND status = 'ENABLED' AND triggering_event LIKE '%INSERT%';
        IF trigger_count <> 0 THEN
            raise_application_error(-20013, 'Review existing insert triggers on ' || p_table || ' before adding an ID default.');
        END IF;
        ensure_sequence(p_table, p_column, p_sequence);
        EXECUTE IMMEDIATE 'ALTER TABLE ' || p_table || ' MODIFY (' || p_column || ' DEFAULT ' || p_sequence || '.NEXTVAL)';
    END;
BEGIN
    ensure_sequence('BOARD', 'BOARDNUM', 'BOARD_SEQUENCE_GENERATOR');
    add_id_default('BOARD_COMMENT', 'COMMENT_NUM', 'OUTVEN_COMMENT_ID_SEQ');
    add_id_default('COMMENTRECOMMEND', 'ID', 'OUTVEN_COMMENT_VOTE_ID_SEQ');
END;
/
