package com.agenticreporter.pack.shop.report;

import com.agenticreporter.identity.CurrentUser;
import com.agenticreporter.reports.QueryResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** The ready-made reports for the pages of the shop system. No model is involved. The user comes from the login token, never from a parameter. */
@RestController
@RequestMapping("/api/v1/reports")
class ReportController {

    private final CurrentUser currentUser;
    private final GetSalesUseCase getSales;
    private final GetProductSalesUseCase getProductSales;
    private final GetProfitUseCase getProfit;
    private final GetCancellationsUseCase getCancellations;
    private final GetTransactionsUseCase getTransactions;
    private final ListOrdersUseCase listOrders;

    ReportController(CurrentUser currentUser, GetSalesUseCase getSales, GetProductSalesUseCase getProductSales, GetProfitUseCase getProfit,
                     GetCancellationsUseCase getCancellations, GetTransactionsUseCase getTransactions, ListOrdersUseCase listOrders) {
        this.currentUser = currentUser;
        this.getSales = getSales;
        this.getProductSales = getProductSales;
        this.getProfit = getProfit;
        this.getCancellations = getCancellations;
        this.getTransactions = getTransactions;
        this.listOrders = listOrders;
    }

    @GetMapping("/sales")
    QueryResult sales(FiguresQuery query) {
        return getSales.execute(query, currentUser.scope());
    }

    @GetMapping("/products")
    QueryResult products(FiguresQuery query) {
        return getProductSales.execute(query, currentUser.scope());
    }

    @GetMapping("/margins")
    QueryResult margins(FiguresQuery query) {
        return getProfit.execute(query, currentUser.scope());
    }

    @GetMapping("/cancellations")
    QueryResult cancellations(FiguresQuery query) {
        return getCancellations.execute(query, currentUser.scope());
    }

    @GetMapping("/transactions")
    QueryResult transactions(FiguresQuery query) {
        return getTransactions.execute(query, currentUser.scope());
    }

    @GetMapping("/orders")
    QueryResult orders(OrdersQuery query) {
        return listOrders.execute(query, currentUser.scope());
    }
}
