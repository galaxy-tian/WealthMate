package com.example.advisor.portfolio.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.advisor.portfolio.dto.AvailableStrategyResponse;
import com.example.advisor.portfolio.dto.PortfolioProductQueryRequest;
import com.example.advisor.portfolio.dto.PortfolioProductResponse;
import com.example.advisor.portfolio.entity.PortfolioProduct;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface PortfolioProductMapper extends BaseMapper<PortfolioProduct> {

    // Lock the product while changing any part of a submitted allocation, including separate rule/holding APIs.
    @org.apache.ibatis.annotations.Select("""
            SELECT CASE WHEN p.status IN ('PENDING_APPROVAL','UNDER_REVIEW') THEN 'SUBMITTED' ELSE p.status END FROM portfolio_product p
            WHERE p.id=#{id} FOR UPDATE
            """)
    String lockHandoffStatus(@Param("id") Long id);

    default void checkHandoffEditable(Long id) {
        if (com.example.advisor.auth.service.impl.WorkspaceAccess.operator()==null) return;
        String status=lockHandoffStatus(id);
        if (status!=null && !"DRAFT".equals(status) && !"REJECTED".equals(status)) {
            throw new com.example.advisor.common.exception.BusinessException(400,"送审或已生效的产品不可直接修改，请先撤回审核或另建版本");
        }
    }

    @org.apache.ibatis.annotations.Select("SELECT EXISTS(SELECT 1 FROM ua_handoff WHERE product_id=#{id})")
    boolean isResearchProduct(@Param("id") Long id);

    @org.apache.ibatis.annotations.Update("UPDATE portfolio_product SET strategy_id=NULL,strategy_version=NULL WHERE id=#{id} AND status IN ('DRAFT','REJECTED')")
    int clearStrategy(@Param("id") Long id);

    default void checkInvestmentEditable(Long id) {
        checkHandoffEditable(id);
        if (isResearchProduct(id))
            throw new com.example.advisor.common.exception.BusinessException(409,
                    "研究交接产品的投资配置已锁定，请提交新版配权并重新回测");
    }

    Page<PortfolioProductResponse> selectProductPage(Page<PortfolioProductResponse> page, @Param("query") PortfolioProductQueryRequest query);

    PortfolioProductResponse selectProductDetail(@Param("productId") Long productId);

    java.util.List<AvailableStrategyResponse> selectAvailableStrategies();

    @org.apache.ibatis.annotations.Select("SELECT strategy_id FROM ua_handoff WHERE strategy_id IS NOT NULL")
    java.util.List<Long> researchStrategies();

    @org.apache.ibatis.annotations.Select("SELECT CAST(payload AS CHAR) FROM wm_product_form WHERE product_id=#{id}")
    String productForm(@Param("id") Long id);

    @org.apache.ibatis.annotations.Select("SELECT COALESCE((SELECT JSON_UNQUOTE(JSON_EXTRACT(payload,'$.supportBuy')) FROM wm_product_form WHERE product_id=#{id}),'true')")
    String allowsPurchase(@Param("id") Long id);

    @org.apache.ibatis.annotations.Select("SELECT COALESCE((SELECT JSON_UNQUOTE(JSON_EXTRACT(payload,'$.supportRedeem')) FROM wm_product_form WHERE product_id=#{id}),'true')")
    String allowsRedemption(@Param("id") Long id);

    @org.apache.ibatis.annotations.Insert("INSERT INTO wm_product_form(product_id,payload) VALUES(#{id},#{doc}) ON DUPLICATE KEY UPDATE payload=VALUES(payload)")
    int saveProductForm(@Param("id") Long id,@Param("doc") String doc);

    @org.apache.ibatis.annotations.Insert("""
        INSERT INTO trade_fee_policy(product_id,cycle_months,effective_from,annual_rate)
        VALUES(#{id},1,#{effective},#{rate})
        """)
    int initializeFeePolicy(@Param("id") Long id,@Param("rate") java.math.BigDecimal rate,
                            @Param("effective") java.time.LocalDate effective);
}
