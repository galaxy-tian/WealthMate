-- Keep the independent data-centre research pool editor away from versioned simulations.
USE advisor_unified_v3;
CREATE OR REPLACE VIEW research_basket AS
 SELECT id,name basket_name,description,owner_id created_by,created_at,updated_at
 FROM ua_portfolio WHERE portfolio_type IS NULL OR portfolio_type <> 'SIMULATION'
 WITH CASCADED CHECK OPTION;
