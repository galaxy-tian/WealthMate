USE advisor_unified_v3;
-- 衍生因子与风格因子视图透出 factor_category，供因子查询页按分类挂载复合评分等分类下的因子。
CREATE OR REPLACE VIEW derivative_factor AS SELECT id,factor_code code,factor_name name,creator_name created_by,created_at,description,formula,status='ACTIVE' enabled,factor_category FROM ua_factor WHERE factor_type='DERIVED' AND status<>'ARCHIVED';
CREATE OR REPLACE VIEW app_style AS SELECT id,factor_name name,creator_name created_by,created_at,description,status='ACTIVE' enabled,factor_category FROM ua_factor WHERE factor_type='STYLE' AND status<>'ARCHIVED';