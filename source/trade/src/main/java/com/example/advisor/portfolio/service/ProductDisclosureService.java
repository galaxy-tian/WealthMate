package com.example.advisor.portfolio.service;

import com.example.advisor.common.api.PageResult;
import com.example.advisor.portfolio.dto.ProductDisclosureQueryRequest;
import com.example.advisor.portfolio.dto.ProductDisclosureRequest;
import com.example.advisor.portfolio.dto.ProductDisclosureResponse;
import com.example.advisor.portfolio.dto.ProductDisclosureStatusRequest;

public interface ProductDisclosureService {

    PageResult<ProductDisclosureResponse> listDisclosures(Long productId, ProductDisclosureQueryRequest request);

    ProductDisclosureResponse getDisclosure(Long id);

    Long createDisclosure(Long productId, ProductDisclosureRequest request);

    void updateDisclosure(Long id, ProductDisclosureRequest request);

    void updateStatus(Long id, ProductDisclosureStatusRequest request);
}
