package com.factor.application.factor;

import com.factor.common.exception.BusinessException;
import com.unified.flow.NavFactorCalculator;
import com.factor.common.model.PageResult;
import com.factor.domain.factor.*;
import com.factor.domain.factor.repository.*;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;

/** All writes target the canonical tables. The legacy JPA projections are for reads. */
@Service
@Profile("jpa")
@Transactional(readOnly=true)
public class UnifiedFactorService implements FactorApplicationService {
    private final JdbcTemplate db;
    private final jakarta.servlet.http.HttpServletRequest http;
    private String writer() {
        Object actor=http.getAttribute("actorId");
        if(actor==null) throw new BusinessException("请先登录");
        var names=db.queryForList("SELECT username FROM account WHERE id=? AND enabled=1 AND user_type IN ('SYSTEM_ADMIN','RESEARCHER')",
                String.class,actor);
        if(names.size()!=1) throw new BusinessException("仅管理员或研究员可编辑因子");
        return names.get(0);
    }
    private final FactorCategoryRepository categories;
    private final FundInfoRepository funds;
    private final BaseFactorRepository base;
    private final DerivativeFactorRepository derived;
    private final StyleFactorRepository styles;

    public UnifiedFactorService(jakarta.servlet.http.HttpServletRequest http, JdbcTemplate db, FactorCategoryRepository categories, FundInfoRepository funds,
                                BaseFactorRepository base, DerivativeFactorRepository derived, StyleFactorRepository styles) {
        this.http=http; this.db=db; this.categories=categories; this.funds=funds; this.base=base; this.derived=derived; this.styles=styles;
    }
    public List<FactorCategoryNode> categoryTree() { return categories.findTree(); }
    public List<FundInfo> funds() { return funds.findAll(); }
    public Optional<BaseFactor> getBaseFactor(String id) { return base.findById(id); }
    public List<DerivativeFactor> listDerivativeFactors() { return derived.findAll(); }
    public List<StyleFactorDefinition> listStyleFactors() { return styles.findAll(); }
    public PageResult<BaseFactor> listBaseFactors(String category, long page, long size) {
        var data=base.findAll().stream().filter(f -> category==null || category.isBlank() || category.equals(f.categoryId())).toList();
        if(page<1 || size<1 || size>10000) throw new BusinessException("分页参数无效");
        return new PageResult<>(data.stream().skip(Math.min(page-1,data.size())*size).limit(size).toList(),page,size,data.size());
    }

    private <V> List<V> series(FactorQueryCondition q,String type,RowMapper<V> map) {
        StringBuilder sql=new StringBuilder("SELECT id,fund_code,factor_id,data_date,value,created_at FROM ua_series WHERE factor_type=?");
        List<Object> params=new ArrayList<>(); params.add(type);
        if(q.factorId()==null || !q.factorId().matches("[0-9]+")) throw new BusinessException("请选择因子");
        sql.append(" AND factor_id=?"); params.add(q.factorId());
        if(q.fundCode()!=null && !q.fundCode().isBlank()){ sql.append(" AND fund_code=?"); params.add(q.fundCode()); }
        if(q.startDate()!=null){ sql.append(" AND data_date>=?"); params.add(q.startDate()); }
        if(q.endDate()!=null){ sql.append(" AND data_date<=?"); params.add(q.endDate()); }
        long size=Math.min(10000,q.size()>0?q.size():90);
        sql.append(" ORDER BY data_date DESC,fund_code LIMIT ? OFFSET ?"); params.add(size); params.add(Math.max(0,q.page()-1)*size);
        return db.query(sql.toString(),map,params.toArray());
    }
    public List<BaseFactorValue> baseFactorValues(FactorQueryCondition q) {
        return series(q,"BASE",(r,i)->new BaseFactorValue(r.getString(1),r.getString(2),r.getString(3),
                r.getDate(4).toLocalDate(),r.getBigDecimal(5),r.getTimestamp(6).toLocalDateTime()));
    }
    public List<DerivativeFactorValue> derivativeFactorValues(FactorQueryCondition q) {
        return series(q,"DERIVED",(r,i)->new DerivativeFactorValue(r.getString(1),r.getString(2),r.getString(3),
                r.getDate(4).toLocalDate(),r.getBigDecimal(5),r.getTimestamp(6).toLocalDateTime()));
    }
    public List<StyleFactorValue> styleFactorValues(FactorQueryCondition q) {
        return series(q,"STYLE",(r,i)->new StyleFactorValue(r.getString(1),r.getString(2),r.getString(3),
                r.getDate(4).toLocalDate(),r.getBigDecimal(5),r.getTimestamp(6).toLocalDateTime()));
    }

    // LAST_INSERT_ID() is connection-scoped. All writes in a publication use one transaction.
    private String lastId() { return db.queryForObject("SELECT LAST_INSERT_ID()",String.class); }
    private void requireEditable(String id,String kind) {
        if(id==null || !id.matches("[0-9]+") || db.queryForList("SELECT id FROM ua_factor WHERE id=? AND factor_type=? AND source_type='CUSTOM' AND creator_id=? AND status<>'ARCHIVED' FOR UPDATE",id,kind,http.getAttribute("actorId")).isEmpty())
            throw new BusinessException("仅能编辑本人创建的自定义因子");
    }
    @Transactional
    public BaseFactor saveBaseFactor(BaseFactor f) {
        NavFactorCalculator.lock(db);
        String actor=writer();
        if(f.code()==null || f.code().isBlank() || f.name()==null || f.name().isBlank()) throw new BusinessException("请填写因子代码和名称");
        if(!f.code().matches("[A-Za-z][A-Za-z0-9_]{0,59}")) throw new BusinessException("编码须为字母开头的字母、数字或下划线");
        if(!List.of("RET_5","RET_21","RET_63","RET_126","RET_252","VOL_252","MDD_252","SHARPE_252","NAV","DAILY_RETURN").contains(Objects.toString(f.fetchLogic(),"")))
            throw new BusinessException("请选择支持的净值计算方式");
        String id=f.id();
        if(id==null || id.isBlank()) {
            db.update("INSERT INTO ua_factor(factor_code,factor_name,source_type,data_source,creator_name,creator_id) SELECT ?,?,'CUSTOM','METADATA_ONLY',username,id FROM ua_user WHERE username=?",f.code(),f.name(),actor);
            id=lastId();
        } else {
            requireEditable(id,"BASE");
            if((!f.enabled() || !f.derivable()) && !db.queryForList("SELECT id FROM ua_component WHERE child_id=?",id).isEmpty())
                throw new BusinessException("仍有上级因子引用，请先移除引用");
            db.update("UPDATE ua_factor SET version=version+1 WHERE id=?",id);
        }
        db.update("""
            UPDATE ua_factor SET factor_code=?,factor_name=?,factor_category=?,data_type=?,value_unit=?,calculation_frequency=?,
             data_source='ua_nav',formula=?,status=?,derivable=?,description=? WHERE id=?
            """,f.code(),f.name(),f.categoryId(),f.dataType(),f.unit(),f.updateFrequency(),f.fetchLogic(),f.enabled()?"ACTIVE":"DISABLED",f.derivable(),f.description(),id);
        String batch="NAV-"+UUID.randomUUID();
        if(f.enabled()) {
            // Do not retain values from the previous formula when the window changes.
            db.update("DELETE FROM ua_factor_value WHERE factor_id=?",id);
            if(new NavFactorCalculator(db).custom(id,f.fetchLogic(),batch)==0)
                throw new BusinessException("有效净值日不足，未发布");
            cascade(id,batch);
        }
        log(id,batch,f.enabled()?"PUBLISH":"DISABLE");
        return base.findById(id).orElseThrow();
    }
    private record Part(String id,BigDecimal weight) {}
    private void validateWeights(String name,List<Part> parts) {
        if(name==null || name.isBlank() || parts.size()>100 || parts.isEmpty() || parts.stream().map(Part::id).distinct().count()!=parts.size()
            || parts.stream().anyMatch(p->p.weight()==null || p.weight().signum()<=0 || p.weight().stripTrailingZeros().scale()>8 || p.id()==null || !p.id().matches("[0-9]+"))
            || parts.stream().map(Part::weight).reduce(BigDecimal.ZERO,BigDecimal::add).compareTo(BigDecimal.valueOf(100))!=0)
            throw new BusinessException("因子名称不能为空，成分不能重复，权重最多八位小数，正权重之和须等于100%");
    }
    private static final String WEIGHTED = """
        SELECT v.target_id,v.value_date,CAST(SUM(v.factor_value*c.weight)/100 AS DECIMAL(25,8)) val
        FROM components c JOIN ua_factor_value v ON v.factor_id=c.child_id
        GROUP BY v.target_id,v.value_date HAVING COUNT(*)=?
        """;
    public List<Map<String,Object>> preview(List<PreviewItem> input,String kind) {
        writer();
        String required=switch(kind) {
            case "derived" -> "BASE";
            case "style" -> "DERIVED";
            default -> throw new BusinessException("只能预览衍生或风格因子");
        };
        var parts=input.stream().map(i->new Part(i.id(),i.weight())).toList();
        validateWeights("preview",parts);
        var params=new ArrayList<Object>();
        for(var part:parts) {
            params.add(part.weight());
            params.add(part.id());
            params.add(required);
        }
        params.add(parts.size());
        var clause=String.join(" UNION ALL ",Collections.nCopies(parts.size(),
            "SELECT id child_id,CAST(? AS DECIMAL(18,8)) weight FROM ua_factor WHERE id=? AND factor_type=? AND status='ACTIVE' AND derivable=1"));
        String sql="WITH components AS ("+clause+"), raw AS ("+WEIGHTED+"""
            )
            SELECT f.fund_code code,f.fund_name name,r.value_date tradeDay,r.val rawScore,
              RANK() OVER(ORDER BY r.val DESC) ranking,
              CAST(100*(1-PERCENT_RANK() OVER(ORDER BY r.val DESC)) AS DECIMAL(12,6)) normalizedScore
            FROM raw r JOIN ua_fund f ON f.id=r.target_id
            WHERE r.value_date=(SELECT MAX(value_date) FROM raw)
            ORDER BY r.val DESC,r.target_id LIMIT 10
            """;
        var rows=db.queryForList(sql,params.toArray());
        if(rows.isEmpty())throw new BusinessException("所选成分无有效共同样本，请检查层级或启用状态");
        return rows;
    }
    public record PreviewItem(String id,BigDecimal weight) {}
    private String publish(String id,String kind,String name,String by,List<Part> parts,String note,String code) {
        NavFactorCalculator.lock(db);
        by=writer();
        validateWeights(name,parts);
        if(code!=null && !code.isBlank() && !code.matches("[A-Za-z][A-Za-z0-9_]{0,59}")) throw new BusinessException("因子编码须为英文字母开头，最长60位");
        if(id==null) {
            db.update("""
                INSERT INTO ua_factor(factor_code,factor_name,factor_type,factor_category,creator_name,source_type,data_source,value_unit,formula)
                VALUES(?, ?, ?, 'cat-5', ?, 'CUSTOM','ua_factor_value','加权值','SUM(value * weight / 100)')
                """,code!=null && !code.isBlank()?code:kind+"_"+UUID.randomUUID().toString().replace("-",""),name,kind,by);
            id=lastId();
        } else {
            requireEditable(id,kind);
            db.update("UPDATE ua_factor SET version=version+1 WHERE id=?",id);
            db.update("DELETE FROM ua_component WHERE parent_id=?",id);
        }
        db.update("UPDATE ua_factor SET factor_name=?,creator_id=(SELECT id FROM ua_user WHERE username=creator_name),description=?,formula='SUM(value * weight / 100)' WHERE id=?",name,note,id);
        String required=kind.equals("STYLE")?"DERIVED":"BASE";
        int pos=0;
        for(Part part:parts) {
            int rows=db.update("""
                INSERT INTO ua_component(parent_id, child_id, weight, sort_no)
                SELECT ?, id, ?, ? FROM ua_factor WHERE id=? AND factor_type=? AND status='ACTIVE' AND derivable=1
                """,id,part.weight(),++pos,part.id(),required);
            if(rows!=1) throw new BusinessException("成分不存在、已禁用或层级不匹配");
        }
        db.update("""
            UPDATE ua_factor f JOIN (
              SELECT IF(COUNT(DISTINCT c.factor_category)=1,MIN(c.factor_category),'cat-5') cat,
                     IF(COUNT(DISTINCT c.value_unit)=1,MIN(c.value_unit),'加权值') unit
              FROM ua_component i JOIN ua_factor c ON c.id=i.child_id WHERE parent_id=?
            ) meta SET f.factor_category=meta.cat,f.value_unit=meta.unit WHERE f.id=?
            """,id,id);
        String batch="WEIGHT-"+UUID.randomUUID();
        compute(id,batch);
        cascade(id,batch);
        return id;
    }
    private void cascade(String id,String batch) {
        for(String parent:db.queryForList("SELECT parent_id FROM ua_component WHERE child_id=?",String.class,id)) {
            db.update("UPDATE ua_factor SET version=version+1 WHERE id=?",parent);
            compute(parent,batch);
            cascade(parent,batch);
        }
    }
    private void compute(String id,String batch) {
        db.update("DELETE FROM ua_factor_value WHERE factor_id=?",id);
        Integer count=db.queryForObject("SELECT COUNT(*) FROM ua_component WHERE parent_id=?",Integer.class,id);
        int n=db.update("""
            INSERT INTO ua_factor_value(factor_id,target_id,value_date,factor_value,source_batch)
            WITH components AS (SELECT child_id,weight FROM ua_component WHERE parent_id=?),
                 raw AS (
            """+WEIGHTED+") SELECT ?,target_id,value_date,val,? FROM raw",id,count,id,batch);
        if(n==0) throw new BusinessException("成分暂无共同的基金与日期，未发布");
        log(id,batch,"PUBLISH");
    }
    private void log(String id,String batch,String action) {
        db.update("""
            INSERT INTO ua_factor_run(batch_no,actor_id,nav_batch,latest_day,state,finished_at)
            SELECT ?,?,(SELECT batch_no FROM ua_research_batch WHERE kind='NAV' ORDER BY id DESC LIMIT 1),
                    MAX(nav_date),'SUCCESS',NOW(6) FROM ua_nav
            ON DUPLICATE KEY UPDATE state='SUCCESS',finished_at=NOW(6),nav_batch=VALUES(nav_batch),latest_day=VALUES(latest_day)
            """,batch,http.getAttribute("actorId"));
        db.update("""
            INSERT INTO ua_factor_job(batch_no,factor_id,factor_code,actor_id,action_type,factor_version,value_count,latest_date)
            SELECT ?,f.id,f.factor_code,?,?,f.version,COUNT(v.id),MAX(v.value_date)
            FROM ua_factor f LEFT JOIN ua_factor_value v ON f.id=v.factor_id WHERE f.id=? GROUP BY f.id
            """,batch,http.getAttribute("actorId"),action,id);
        if("ARCHIVE".equals(action))return;
        db.update("UPDATE factor_tree_node n JOIN ua_factor f ON f.id=n.factor_id SET n.node_name=f.factor_name WHERE f.id=?",id);
        db.update("""
            INSERT INTO factor_tree_node(tree_id,node_name,node_type,factor_id,sort_no)
            SELECT t.id,f.factor_name,'FACTOR',f.id,f.id FROM factor_tree t CROSS JOIN ua_factor f
            WHERE t.tree_code='PUBLIC_NAV' AND f.id=? AND NOT EXISTS
            (SELECT 1 FROM factor_tree_node n WHERE n.tree_id=t.id AND n.factor_id=f.id)
            """,id);
        db.update("""
            INSERT INTO derived_factor_calculation(derived_factor_id,calculation_date,calculation_status,total_fund_count,success_count,failure_count,started_at,finished_at,operator_name)
            SELECT f.id,v.value_date,'SUCCESS',COUNT(*),COUNT(*),0,NOW(),NOW(),?
            FROM ua_factor f JOIN ua_factor_value v ON v.factor_id=f.id
            WHERE f.id=? AND f.factor_type='DERIVED' AND v.value_date=(SELECT MAX(value_date) FROM ua_factor_value WHERE factor_id=?)
            GROUP BY f.id,v.value_date
            """,writer(),id,id);

    }
    private void remove(String id,String kind) {
        NavFactorCalculator.lock(db);
        writer();
        requireEditable(id,kind);
        if(!db.queryForList("SELECT id FROM ua_component WHERE child_id=?",id).isEmpty()) throw new BusinessException("因子仍被引用");
        db.update("DELETE FROM factor_tree_node WHERE factor_id=?",id);
        db.update("DELETE FROM ua_factor_pin WHERE factor_id=?",id);
        db.update("DELETE FROM ua_component WHERE parent_id=?",id);
        db.update("UPDATE ua_factor SET status='ARCHIVED',version=version+1 WHERE id=?",id);
        log(id,"ARCHIVE-"+UUID.randomUUID(),"ARCHIVE");
    }
    @Transactional
    public Map<String,Object> recompute(String batch) {
        NavFactorCalculator.lock(db);
        writer();
        var navBatch=db.queryForObject("SELECT (SELECT batch_no FROM ua_research_batch WHERE kind='NAV' ORDER BY id DESC LIMIT 1)",String.class);
        int count=new NavFactorCalculator(db).rebuild(batch,((Number)http.getAttribute("actorId")).longValue(),navBatch,null);
        if(count==0)throw new BusinessException("暂无可计算的净值记录");
        return Map.of("batch",batch,"coreRows",count,"asOf",db.queryForObject("SELECT MAX(nav_date) FROM ua_nav",String.class));
    }
    @Transactional public DerivativeFactor createDerivativeFactor(DerivativeFactorCreateRequest r,String by){return updateDerivativeFactor(null,r,by);}
    @Transactional public DerivativeFactor updateDerivativeFactor(String id,DerivativeFactorCreateRequest r,String by){
        if(r.items()==null || (r.formula()!=null && !r.formula().isBlank() && !"SUM(value * weight / 100)".equals(r.formula())))
            throw new BusinessException("只支持完整样本按原值加权，不能提交未实现的公式");
        return derived.findById(publish(id,"DERIVED",r.name(),by,r.items().stream().map(p->new Part(p.baseFactorId(),p.weight())).toList(),r.description(),r.code())).orElseThrow();
    }
    @Transactional public StyleFactorDefinition createStyleFactor(StyleFactorCreateRequest r,String by){return updateStyleFactor(null,r,by);}
    @Transactional public StyleFactorDefinition updateStyleFactor(String id,StyleFactorCreateRequest r,String by){
        if(r.items()==null)throw new BusinessException("请选择衍生因子");
        return styles.findById(publish(id,"STYLE",r.name(),by,r.items().stream().map(p->new Part(p.derivativeFactorId(),p.weight())).toList(),r.description(),null)).orElseThrow();
    }
    @Transactional public void deleteDerivativeFactor(String id){remove(id,"DERIVED");}
    @Transactional public void deleteStyleFactor(String id){remove(id,"STYLE");}
}
