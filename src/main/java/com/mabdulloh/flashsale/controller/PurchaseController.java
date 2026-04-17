package com.mabdulloh.flashsale.controller;

import com.mabdulloh.flashsale.common.ApiConstant;
import com.mabdulloh.flashsale.dto.request.PurchaseRequest;
import com.mabdulloh.flashsale.dto.response.PurchaseResponse;
import com.mabdulloh.flashsale.enums.PurchaseStatus;
import com.mabdulloh.flashsale.service.FlashSaleService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(ApiConstant.API_BUY_ROUTE)
@RequiredArgsConstructor
public class PurchaseController {

    private final FlashSaleService flashSaleService;

    @PostMapping
    public ResponseEntity<PurchaseResponse> buy(@RequestBody PurchaseRequest request) {
        PurchaseResponse response = flashSaleService.processPurchase(request);

        if (PurchaseStatus.SUCCESS.equals(response.status())) {
            return ResponseEntity.accepted().body(response);
        } else {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(response);
        }
    }
}
