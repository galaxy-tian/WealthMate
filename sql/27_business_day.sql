USE advisor_unified_v3;

-- 同一套联合实例共用一个指令业务日。首次启动采用启动配置，以后由估值事务单向推进。
CREATE TABLE IF NOT EXISTS wm_business_day (
    id TINYINT PRIMARY KEY, business_day DATE NOT NULL,
    close_run_id BIGINT NULL, updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    CHECK(id=1), FOREIGN KEY(close_run_id) REFERENCES wm_close_run(id)
) ENGINE=InnoDB;
INSERT IGNORE INTO wm_business_day(id,business_day,close_run_id)
SELECT 1,nav_date,id FROM wm_close_run
WHERE finished_at IS NOT NULL AND accounts+products>0 ORDER BY nav_date DESC, id DESC LIMIT 1;
