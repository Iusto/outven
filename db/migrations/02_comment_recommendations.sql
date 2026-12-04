-- Oracle 18c SQL*Plus / SQLcl. Run as the schema owner with Outven stopped.
-- Back up the schema first. Oracle commits DDL implicitly. This script is restartable.
-- A nonzero preflight count requires reviewing existing votes before running the DDL.
-- No votes or historical counters are deleted or reconstructed.
WHENEVER SQLERROR EXIT FAILURE ROLLBACK
DECLARE
    vote_table VARCHAR2(30);
    vote_comment VARCHAR2(30);
    vote_member VARCHAR2(30);
    board_id VARCHAR2(30);
    parent_id VARCHAR2(30);
    invalid_count NUMBER;
    already_unique NUMBER;

    FUNCTION variant(p_table VARCHAR2, p_current VARCHAR2, p_old VARCHAR2) RETURN VARCHAR2 IS
        found NUMBER;
        selected VARCHAR2(30);
    BEGIN
        IF p_table IS NULL THEN
            SELECT COUNT(*), MIN(table_name) INTO found, selected FROM user_tables
             WHERE table_name IN (p_current, p_old);
        ELSE
            SELECT COUNT(*), MIN(column_name) INTO found, selected FROM user_tab_columns
             WHERE table_name = p_table AND column_name IN (p_current, p_old);
        END IF;
        IF found <> 1 THEN
            raise_application_error(-20001, 'Expected exactly one of ' || p_current || ' or ' || p_old);
        END IF;
        RETURN selected;
    END;

    PROCEDURE rename_column(p_table VARCHAR2, p_old VARCHAR2, p_new VARCHAR2) IS
    BEGIN
        IF p_old <> p_new THEN
            EXECUTE IMMEDIATE 'ALTER TABLE ' || p_table || ' RENAME COLUMN ' || p_old || ' TO ' || p_new;
        END IF;
    END;

    PROCEDURE require_column(p_column VARCHAR2) IS
        null_allowed VARCHAR2(1);
    BEGIN
        SELECT nullable INTO null_allowed FROM user_tab_columns
         WHERE table_name = 'COMMENTRECOMMEND' AND column_name = p_column;
        IF null_allowed = 'Y' THEN
            EXECUTE IMMEDIATE 'ALTER TABLE COMMENTRECOMMEND MODIFY (' || p_column || ' NOT NULL)';
        END IF;
    END;
BEGIN
    vote_table := variant(NULL, 'COMMENTRECOMMEND', 'COMMENT_RECOMMEND');
    vote_comment := variant(vote_table, 'COMMENTNUM', 'COMMENT_NUM');
    vote_member := variant(vote_table, 'MEMBERID', 'MEMBER_ID');
    board_id := variant('BOARD_COMMENT', 'BOARDNUM', 'BOARD_NUM');
    parent_id := variant('BOARD_COMMENT', 'PARENTCOMMENTNUM', 'PARENT_COMMENT_NUM');

    EXECUTE IMMEDIATE 'SELECT COUNT(*) FROM (SELECT ' || vote_comment || ', ' || vote_member ||
        ' FROM ' || vote_table || ' GROUP BY ' || vote_comment || ', ' || vote_member ||
        ' HAVING COUNT(*) > 1)' INTO invalid_count;
    IF invalid_count > 0 THEN
        raise_application_error(-20002, 'Duplicate member/comment groups: ' || invalid_count);
    END IF;
    EXECUTE IMMEDIATE 'SELECT COUNT(*) FROM ' || vote_table || ' r WHERE r.' || vote_member ||
        ' IS NULL OR NOT EXISTS (SELECT 1 FROM board_comment c WHERE c.comment_num = r.' ||
        vote_comment || ')' INTO invalid_count;
    IF invalid_count > 0 THEN
        raise_application_error(-20003, 'Missing member ID or parent comment on votes: ' || invalid_count);
    END IF;
    EXECUTE IMMEDIATE 'SELECT COUNT(*) FROM board_comment c WHERE NVL(c.recommend, 0) <> ' ||
        '(SELECT COUNT(*) FROM ' || vote_table || ' r WHERE r.' || vote_comment || ' = c.comment_num)'
        INTO invalid_count;
    IF invalid_count > 0 THEN
        raise_application_error(-20004, 'Comments with unmatched vote counters: ' || invalid_count);
    END IF;

    IF vote_table <> 'COMMENTRECOMMEND' THEN
        EXECUTE IMMEDIATE 'ALTER TABLE COMMENT_RECOMMEND RENAME TO COMMENTRECOMMEND';
    END IF;
    rename_column('COMMENTRECOMMEND', vote_comment, 'COMMENTNUM');
    rename_column('COMMENTRECOMMEND', vote_member, 'MEMBERID');
    rename_column('BOARD_COMMENT', board_id, 'BOARDNUM');
    rename_column('BOARD_COMMENT', parent_id, 'PARENTCOMMENTNUM');

    UPDATE board_comment SET recommend = 0 WHERE recommend IS NULL;
    require_column('COMMENTNUM');
    require_column('MEMBERID');
    SELECT COUNT(*) INTO already_unique FROM (
        SELECT u.constraint_name FROM user_constraints u JOIN user_cons_columns c
          ON c.constraint_name = u.constraint_name AND c.table_name = u.table_name
        WHERE u.table_name = 'COMMENTRECOMMEND' AND u.constraint_type IN ('P','U')
          AND u.status = 'ENABLED' AND u.validated = 'VALIDATED'
        GROUP BY u.constraint_name
        HAVING COUNT(*) = 2 AND COUNT(CASE WHEN c.column_name IN ('COMMENTNUM','MEMBERID') THEN 1 END) = 2
    );
    IF already_unique = 0 THEN
        EXECUTE IMMEDIATE 'ALTER TABLE COMMENTRECOMMEND ADD CONSTRAINT UK_COMMENTRECOMMEND_MEMBER UNIQUE (COMMENTNUM,MEMBERID)';
    END IF;
    COMMIT;
END;
/
