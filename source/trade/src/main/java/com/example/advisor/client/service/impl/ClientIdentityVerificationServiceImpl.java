package com.example.advisor.client.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.advisor.auth.dto.AuthenticatedClient;
import com.example.advisor.auth.service.impl.ClientIdentityResolver;
import com.example.advisor.client.dto.ClientIdentityVerificationRequest;
import com.example.advisor.client.dto.ClientIdentityVerificationResponse;
import com.example.advisor.client.entity.ClientIdentityVerification;
import com.example.advisor.client.mapper.ClientIdentityVerificationMapper;
import com.example.advisor.client.service.ClientIdentityVerificationService;
import com.example.advisor.client.service.ClientLabelSupport;
import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.portfolio.entity.PortfolioProduct;
import com.example.advisor.portfolio.mapper.PortfolioProductMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class ClientIdentityVerificationServiceImpl implements ClientIdentityVerificationService {

    private static final String DEFAULT_SCENE = "PURCHASE";

    private final ClientIdentityResolver clientIdentityResolver;
    private final PortfolioProductMapper productMapper;
    private final ClientIdentityVerificationMapper verificationMapper;

    @Override
    public ClientIdentityVerificationResponse status(String authorization, Long productId, String tradeScene) {
        AuthenticatedClient client = clientIdentityResolver.requireClient(authorization);
        requireListedProduct(productId);
        ClientIdentityVerification verification = latest(client.getCustomerId(), productId, scene(tradeScene));
        return toResponse(productId, scene(tradeScene), verification);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ClientIdentityVerificationResponse verify(String authorization, ClientIdentityVerificationRequest request) {
        AuthenticatedClient client = clientIdentityResolver.requireClient(authorization);
        if (request == null || request.getProductId() == null) {
            throw new BusinessException(400, "缺少组合产品");
        }
        Long productId = request.getProductId();
        String scene = scene(request.getTradeScene());
        requireListedProduct(productId);
        ClientIdentityVerification existing = latest(client.getCustomerId(), productId, scene);
        if (existing != null && "VERIFIED".equals(ClientLabelSupport.normalize(existing.getStatus()))) {
            return toResponse(productId, scene, existing);
        }

        ClientIdentityVerification verification = existing == null ? new ClientIdentityVerification() : existing;
        verification.setCustomerId(client.getCustomerId());
        verification.setProductId(productId);
        verification.setVerificationScene(scene);
        verification.setVerificationMethod("PC_WEB");
        verification.setStatus("VERIFIED");
        verification.setVerifiedAt(LocalDateTime.now());
        verification.setRemark("本人身份验证记录");
        verification.setUpdatedAt(LocalDateTime.now());
        try {
            if (verification.getId() == null) {
                verification.setCreatedAt(LocalDateTime.now());
                verificationMapper.insert(verification);
            } else {
                verificationMapper.updateById(verification);
            }
        } catch (DuplicateKeyException ex) {
            ClientIdentityVerification duplicated = latest(client.getCustomerId(), productId, scene);
            if (duplicated != null) {
                duplicated.setStatus("VERIFIED");
                duplicated.setVerificationMethod("PC_WEB");
                duplicated.setVerifiedAt(LocalDateTime.now());
                duplicated.setUpdatedAt(LocalDateTime.now());
                verificationMapper.updateById(duplicated);
                return toResponse(productId, scene, duplicated);
            }
            throw ex;
        }
        return toResponse(productId, scene, verification);
    }

    private ClientIdentityVerification latest(Long customerId, Long productId, String scene) {
        return verificationMapper.selectOne(new LambdaQueryWrapper<ClientIdentityVerification>()
                .eq(ClientIdentityVerification::getCustomerId, customerId)
                .eq(ClientIdentityVerification::getProductId, productId)
                .eq(ClientIdentityVerification::getVerificationScene, scene)
                .eq(ClientIdentityVerification::getStatus, "VERIFIED")
                .orderByDesc(ClientIdentityVerification::getVerifiedAt)
                .orderByDesc(ClientIdentityVerification::getId)
                .last("LIMIT 1"));
    }

    private PortfolioProduct requireListedProduct(Long productId) {
        if (productId == null) {
            throw new BusinessException(400, "缺少组合产品");
        }
        PortfolioProduct product = productMapper.selectById(productId);
        if (product == null || !"LISTED".equals(ClientLabelSupport.normalize(product.getStatus()))) {
            throw new BusinessException(404, "组合产品不存在或不可购买");
        }
        return product;
    }

    private String scene(String value) {
        String normalized = ClientLabelSupport.normalize(value);
        return normalized == null || normalized.isBlank() ? DEFAULT_SCENE : normalized;
    }

    private ClientIdentityVerificationResponse toResponse(Long productId, String scene, ClientIdentityVerification verification) {
        ClientIdentityVerificationResponse response = new ClientIdentityVerificationResponse();
        response.setVerificationId(verification == null ? null : verification.getId());
        response.setProductId(productId);
        response.setTradeScene(scene);
        response.setVerified(verification != null && "VERIFIED".equals(ClientLabelSupport.normalize(verification.getStatus())));
        response.setVerificationMethod(verification == null ? null : verification.getVerificationMethod());
        response.setVerifiedAt(verification == null ? null : verification.getVerifiedAt());
        return response;
    }
}
