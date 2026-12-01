package net.ankio.ledger.core

import org.junit.Assert.*
import org.junit.Test

class AccessibilityBillFallbackTest {
    private val wechat = "com.tencent.mm.framework.app.UIPageFragmentActivity"
    private val alipay = "com.alipay.android.app.flybird.ui.window.FlyBirdWindowActivity"

    @Test fun parsesWechatFastExitPaymentWithMerchantAndCategory() {
        val page = PaymentPage(PaymentApps.WECHAT, 7, wechat, listOf("支付成功", "星巴克咖啡", "¥35.00", "完成"))
        val match = requireNotNull(PaymentPageDetector.detect(page))
        val bill = requireNotNull(AccessibilityBillFallback.parse(match, 1_760_000_000_000L))
        assertEquals(3500L, bill.amountCents)
        assertEquals(Direction.EXPENSE, bill.direction)
        assertEquals("星巴克咖啡", bill.merchant)
        assertEquals("餐饮美食", bill.category)
        assertTrue(bill.reliable)
        assertEquals(AccessibilityBillFallback.REASON, bill.reason)
    }

    @Test fun parsesAlipayTransferRecipientAndBareAmount() {
        val transfer = requireNotNull(PaymentPageDetector.detect(PaymentPage(PaymentApps.ALIPAY, 9, alipay, listOf("转账成功", "-123.45", "给测试收款人"))))
        val transferBill = requireNotNull(AccessibilityBillFallback.parse(transfer, 1_760_000_000_000L))
        assertEquals(12345L, transferBill.amountCents)
        assertEquals("测试收款人", transferBill.merchant)

        val bare = requireNotNull(PaymentPageDetector.detect(PaymentPage(PaymentApps.WECHAT, 9, wechat, listOf("支付成功", "滴滴出行", "18.50", "完成"))))
        val bareBill = requireNotNull(AccessibilityBillFallback.parse(bare, 1_760_000_000_000L))
        assertEquals(1850L, bareBill.amountCents)
        assertEquals("滴滴出行", bareBill.merchant)
        assertEquals("交通出行", bareBill.category)
    }

    @Test fun ignoresPromotionalLinesAndPreservesTransactionDetails() {
        val page = PaymentPage(
            PaymentApps.WECHAT,
            11,
            wechat,
            listOf(
                "支付成功",
                "瑞幸咖啡",
                "¥19.90",
                "立减优惠5.00元",
                "领取优惠券",
                "付款时间",
                "2026年10月17日 14:25:00",
                "交易单号",
                "4200002400202610179988776655",
                "返回商家",
            ),
        )
        val match = requireNotNull(PaymentPageDetector.detect(page))
        val bill = requireNotNull(AccessibilityBillFallback.parse(match, 1_792_247_100_000L))
        assertEquals(1990L, bill.amountCents)
        assertEquals("瑞幸咖啡", bill.merchant)
        assertEquals("4200002400202610179988776655", bill.transactionId)
        assertTrue(bill.timeExplicit)
    }

    @Test fun parsesWechatTransferAndEcommerceFastExitResults() {
        val transfer = requireNotNull(
            PaymentPageDetector.detect(
                PaymentPage(
                    PaymentApps.WECHAT,
                    12,
                    "com.tencent.mm.plugin.remittance.ui.RemittanceResultNewUI",
                    listOf("待张三确认收款", "¥88.00", "完成"),
                )
            )
        )
        val transferBill = requireNotNull(AccessibilityBillFallback.parse(transfer, 1_760_000_000_000L))
        assertEquals(8800L, transferBill.amountCents)
        assertEquals(Direction.EXPENSE, transferBill.direction)
        assertEquals("张三", transferBill.merchant)

        val meituan = requireNotNull(
            PaymentPageDetector.detect(
                PaymentPage(
                    PaymentApps.MEITUAN,
                    13,
                    "com.sankuai.meituan.pay.CashierResultActivity",
                    listOf("下单成功", "喜茶外卖", "实付 ¥32.00", "查看订单"),
                )
            )
        )
        val meituanBill = requireNotNull(AccessibilityBillFallback.parse(meituan, 1_760_000_000_000L))
        assertEquals(3200L, meituanBill.amountCents)
        assertEquals("喜茶外卖", meituanBill.merchant)
        assertEquals("餐饮美食", meituanBill.category)

        val jd = requireNotNull(
            PaymentPageDetector.detect(
                PaymentPage(
                    PaymentApps.JD,
                    14,
                    "com.jingdong.app.mall.pay.PaySuccessActivity",
                    listOf("支付成功", "京东自营旗舰店", "实付款 ¥129.00", "推荐商品 ¥49.00", "查看订单"),
                )
            )
        )
        val jdBill = requireNotNull(AccessibilityBillFallback.parse(jd, 1_760_000_000_000L))
        assertEquals(12900L, jdBill.amountCents)
        assertEquals("购物消费", jdBill.category)

        val tap = requireNotNull(
            PaymentPageDetector.detect(
                PaymentPage(
                    PaymentApps.ALIPAY,
                    15,
                    "${PaymentApps.ALIPAY}.DialogResultWindow",
                    listOf("碰一下支付成功", "瑞幸咖啡", "¥16.80", "立省", "¥3.20", "开通指纹支付更快捷", "完成"),
                )
            )
        )
        val tapBill = requireNotNull(AccessibilityBillFallback.parse(tap, 1_760_000_000_000L))
        assertEquals(1680L, tapBill.amountCents)
        assertEquals("瑞幸咖啡", tapBill.merchant)
        assertEquals("餐饮美食", tapBill.category)

        val douyin = requireNotNull(
            PaymentPageDetector.detect(
                PaymentPage(
                    PaymentApps.DOUYIN,
                    16,
                    "${PaymentApps.DOUYIN}.DialogResultWindow",
                    listOf("支付成功", "抖音自营好物", "实付 ¥59.00", "已省", "¥10.00", "返回直播间"),
                )
            )
        )
        val douyinBill = requireNotNull(AccessibilityBillFallback.parse(douyin, 1_760_000_000_000L))
        assertEquals(5900L, douyinBill.amountCents)
        assertEquals("购物消费", douyinBill.category)

        val split = requireNotNull(
            PaymentPageDetector.detect(
                PaymentPage(
                    PaymentApps.MEITUAN,
                    17,
                    "com.sankuai.meituan.pay.CashierResultActivity",
                    listOf("支付成功", "星巴克外卖", "实付", "¥", "28", ".50", "猜你喜欢", "¥99.00", "查看订单"),
                )
            )
        )
        val splitBill = requireNotNull(AccessibilityBillFallback.parse(split, 1_760_000_000_000L))
        assertEquals(2850L, splitBill.amountCents)
        assertEquals("星巴克外卖", splitBill.merchant)
        assertEquals("餐饮美食", splitBill.category)
    }

    @Test fun rejectsSensitiveOrUnsupportedOrZeroMatches() {
        val valid = requireNotNull(PaymentPageDetector.detect(PaymentPage(PaymentApps.WECHAT, 1, wechat, listOf("支付成功", "¥12.00", "完成"))))
        assertNull(AccessibilityBillFallback.parse(valid.copy(texts = listOf("支付成功", "¥12.00", "请输入支付密码")), 1_760_000_000_000L))
        assertNull(AccessibilityBillFallback.parse(valid.copy(amountCents = 0L), 1_760_000_000_000L))
        assertNull(AccessibilityBillFallback.parse(valid.copy(packageName = "com.example.unknown"), 1_760_000_000_000L))
    }
}
