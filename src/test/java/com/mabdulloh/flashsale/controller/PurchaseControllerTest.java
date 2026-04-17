package com.mabdulloh.flashsale.controller;

import com.mabdulloh.flashsale.dto.request.PurchaseRequest;
import com.mabdulloh.flashsale.dto.response.PurchaseResponse;
import com.mabdulloh.flashsale.enums.PurchaseStatus;
import com.mabdulloh.flashsale.service.FlashSaleService;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PurchaseControllerTest {

    @Test
    void buy_whenSuccess_returnsAccepted() {
        FlashSaleService service = mock(FlashSaleService.class);
        PurchaseController controller = new PurchaseController(service);

        PurchaseRequest req = new PurchaseRequest(1L, "u1");
        when(service.processPurchase(req)).thenReturn(new PurchaseResponse("ok", PurchaseStatus.SUCCESS));

        ResponseEntity<?> resp = controller.buy(req);
        assertEquals(HttpStatus.ACCEPTED, resp.getStatusCode());
        assertEquals(PurchaseStatus.SUCCESS, ((PurchaseResponse) resp.getBody()).status());
    }

    @Test
    void buy_whenFailed_returnsConflict() {
        FlashSaleService service = mock(FlashSaleService.class);
        PurchaseController controller = new PurchaseController(service);

        PurchaseRequest req = new PurchaseRequest(1L, "u1");
        when(service.processPurchase(req)).thenReturn(new PurchaseResponse("fail", PurchaseStatus.FAILED));

        ResponseEntity<?> resp = controller.buy(req);
        assertEquals(HttpStatus.CONFLICT, resp.getStatusCode());
        assertEquals(PurchaseStatus.FAILED, ((PurchaseResponse) resp.getBody()).status());
    }
}

