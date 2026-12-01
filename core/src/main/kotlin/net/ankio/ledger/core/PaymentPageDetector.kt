package net.ankio.ledger.core

data class PaymentPage(val packageName: String, val windowId: Int, val activity: String, val texts: List<String>, val editable: Boolean = false)
data class PaymentMatch(
    val signature: String,
    val transactionId: String?,
    val packageName: String,
    val windowId: Int,
    val activity: String,
    val eventIdentity: String = signature,
    val texts: List<String> = emptyList(),
    val amountCents: Long? = null,
)

object PaymentPageDetector {
    const val WECHAT_FRAMEWORK_RESULT = "com.tencent.mm.framework.app.UIPageFragmentActivity"
    const val WECHAT_LITE_RESULT = "com.tencent.mm.plugin.lite.ui.WxaLiteAppTransparentLiteUI"
    const val WECHAT_LITE_OPAQUE_RESULT = "com.tencent.mm.plugin.lite.ui.WxaLiteAppLiteUI"
    private val dedicatedWechatResults = setOf(
        "com.tencent.mm.plugin.remittance.ui.RemittanceResultNewUI",
        "com.tencent.mm.plugin.remittance.ui.RemittanceResultUI",
        "com.tencent.mm.plugin.remittance.ui.RemittanceResultOldUI",
        "com.tencent.mm.plugin.remittance.ui.RemittanceOSUI",
    )
    private val wechatTransferResultActivities = dedicatedWechatResults + setOf(
        WECHAT_FRAMEWORK_RESULT,
        WECHAT_LITE_RESULT,
        WECHAT_LITE_OPAQUE_RESULT,
    )
    private val successStatuses = setOf(
        "支付成功",
        "付款成功",
        "交易成功",
        "转账成功",
        "已转账",
        "已存入对方零钱",
        "转账已发起",
        "购买成功",
        "对方已收钱",
        "对方已收款",
        "已被接收",
        "碰一下支付成功",
        "碰一碰支付成功",
        "碰一下付款成功",
        "碰一碰付款成功",
        "免密支付成功",
        "极速支付成功",
        "微信支付成功",
        "支付宝支付成功",
        "美团支付成功",
        "多多支付成功",
        "京东支付成功",
        "抖音支付成功",
        "扣款成功",
        "成功扣款",
    )
    private val ecommerceOrderSuccessStatuses = setOf("下单成功", "拼单成功")
    private val incomingTransferTerms = setOf(
        "确认收款",
        "确认收钱",
        "立即收款",
        "待收款",
        "待你收款",
        "待我收款",
        "已收款",
        "已收钱",
        "收款成功",
        "已存入零钱",
        "收款到账",
    )
    private val historicalTexts = setOf("全部账单", "账单详情", "交易详情", "转账详情", "账单服务", "订单详情")
    private val liveOrderInfoExcludedTerms = setOf("账单服务", "对订单有疑惑", "收款方服务", "查看账单")
    private val coreProhibited = listOf(
        "请输入支付密码",
        "输入密码",
        "确认支付",
        "确认付款",
        "支付失败",
        "付款失败",
        "转账失败",
        "交易失败",
        "交易关闭",
        "已退还",
        "退款中",
        "待支付",
        "等待付款",
        "0元下单",
        "确认收货后再付款",
        "尚未扣款",
        "货到付款",
    )
    private val orderOnlyProhibited = listOf(
        "待付款",
        "提交订单",
        "确认订单",
        "去支付",
        "立即支付",
        "去付款",
    )
    private val payLaterPromo = Regex("(?:开通|开启|升级|享受)先用后付")
    private val transactionLabels = listOf("交易单号", "转账单号", "支付宝交易号", "交易号", "订单编号", "订单号")
    private val actualAmountLabels = listOf(
        "实付款",
        "实付金额",
        "实付合计",
        "合计实付",
        "实际付款",
        "实际支付",
        "共实付",
        "合计支付",
        "支付金额",
        "付款金额",
        "转账金额",
        "收款金额",
        "共支付",
        "已支付",
        "已付款",
        "美团支付",
        "美团月付",
        "多多支付",
        "京东支付",
        "白条支付",
        "抖音支付",
        "抖音月付",
        "实付",
    )
    private val promotionLabels = listOf(
        "领取",
        "领券",
        "优惠券",
        "代金券",
        "抵扣券",
        "红包",
        "积分",
        "返现",
        "立减",
        "补贴",
        "优惠金额",
        "已优惠",
        "共优惠",
        "优惠",
        "已省",
        "共省",
        "立省",
        "省了",
        "省钱",
        "折扣",
        "抵扣",
        "减免",
        "满减",
        "原价",
        "订单金额",
        "商品总价",
        "商品金额",
        "总价",
        "免息",
        "分期",
        "每期",
        "最高",
        "最多",
        "奖励",
        "会员价",
        "开通",
        "下次",
        "再减",
        "猜你喜欢",
        "推荐",
        "拼单省",
    )
    private val idPattern = Regex("[0-9A-Za-z]{16,64}")
    private val bareAmount = Regex("[+\\-−]?(?:[0-9]{1,3}(?:,[0-9]{3})+|[0-9]{1,9})\\.[0-9]{2}")
    private val currencyAmount = Regex("[¥][+\\-−]?((?:[0-9]{1,3}(?:,[0-9]{3})+|[0-9]{1,9})(?:\\.[0-9]{1,2})?)|((?:[0-9]{1,3}(?:,[0-9]{3})+|[0-9]{1,9})(?:\\.[0-9]{1,2})?)元")

    private val historyActivity = Regex("detail|orderinfo|billhistory|transactionrecord",RegexOption.IGNORE_CASE)
    private const val WECHAT_ORDER_INFO_UI = "com.tencent.mm.plugin.wallet_core.ui.WalletOrderInfoNewUI"
    private val whitespace = Regex("\\s+")
    private val splitSign = Regex("^[-−]$")
    private val splitCurrency = Regex("^[-−]?[¥￥]$")
    private val splitInt = Regex("^(?:[0-9]{1,7}|[0-9]{1,3}(?:,[0-9]{3})+)$")
    private val splitCurrencyInt = Regex("^[-−]?[¥￥](?:[0-9]{1,7}|[0-9]{1,3}(?:,[0-9]{3})+)$")
    private val splitNum = Regex("^(?:[0-9]{1,7}|[0-9]{1,3}(?:,[0-9]{3})+)(?:\\.[0-9]{1,2})?$")
    private val splitDec = Regex("^\\.[0-9]{1,2}$")
    private val splitSignedMoney = Regex("^[¥￥](?:[0-9]{1,7}|[0-9]{1,3}(?:,[0-9]{3})+)(?:\\.[0-9]{1,2})?$")
    private val splitUnitAttachable = Regex("^[-−]?[¥￥]?(?:[0-9]{1,7}|[0-9]{1,3}(?:,[0-9]{3})+)(?:\\.[0-9]{1,2})?$")
    private val receivedStatus = Regex("^.{1,40}已收[款钱]$")
    private val outgoingTransferStatus = Regex("^(?:已向.{1,40}转账|已存入.{1,40}(?:的)?零钱|向.{1,40}转账成功|转账给.{1,40}成功)$")
    private val awaitingRecipientStatus = Regex("^(?:待|等待).{1,40}(?:确认)?收[款钱]$")
    private val successWithMessage = Regex("^(?:(?:碰一下|碰一碰|免密|极速|微信|支付宝|美团|多多|京东|抖音)?(?:支付成功|付款成功|转账成功|交易成功|已转账|购买成功))(?:[，,:：!！。.].{0,80})?$")
    private val clockText = Regex("\\d{1,2}:\\d{2}(:\\d{2})?")

    internal fun coalesceRawAmountTokens(rawTokens: List<String>): List<String> {
        val tokens = rawTokens.map { normalize(it).trim() }.filter(String::isNotBlank)
        val result = ArrayList<String>(tokens.size)
        var i = 0
        while (i < tokens.size) {
            val t0 = tokens[i].replace(whitespace, "")
            val t1 = tokens.getOrNull(i + 1)?.replace(whitespace, "")
            val t2 = tokens.getOrNull(i + 2)?.replace(whitespace, "")
            val t3 = tokens.getOrNull(i + 3)?.replace(whitespace, "")
            val t4 = tokens.getOrNull(i + 4)?.replace(whitespace, "")
            when {
                splitSign.matches(t0) && t1 in setOf("¥", "￥") && t2 != null && splitInt.matches(t2) && t3 != null && splitDec.matches(t3) -> {
                    val unit = if (t4 == "元") "元" else ""
                    result.add("$t0¥$t2$t3$unit")
                    i += if (unit.isEmpty()) 4 else 5
                }
                splitSign.matches(t0) && t1 in setOf("¥", "￥") && t2 != null && splitNum.matches(t2) -> {
                    val unit = if (t3 == "元") "元" else ""
                    result.add("$t0¥$t2$unit")
                    i += if (unit.isEmpty()) 3 else 4
                }
                splitSign.matches(t0) && t1 != null && splitSignedMoney.matches(t1) -> {
                    val unit = if (t2 == "元") "元" else ""
                    result.add("$t0${t1.replace('￥', '¥')}$unit")
                    i += if (unit.isEmpty()) 2 else 3
                }
                splitCurrency.matches(t0) && t1 != null && splitInt.matches(t1) && t2 != null && splitDec.matches(t2) -> {
                    val unit = if (t3 == "元") "元" else ""
                    result.add("${t0.replace('￥', '¥')}$t1$t2$unit")
                    i += if (unit.isEmpty()) 3 else 4
                }
                splitCurrency.matches(t0) && t1 != null && splitNum.matches(t1) -> {
                    val unit = if (t2 == "元") "元" else ""
                    result.add("${t0.replace('￥', '¥')}$t1$unit")
                    i += if (unit.isEmpty()) 2 else 3
                }
                splitCurrencyInt.matches(t0) && t1 != null && splitDec.matches(t1) -> {
                    val unit = if (t2 == "元") "元" else ""
                    result.add("${t0.replace('￥', '¥')}$t1$unit")
                    i += if (unit.isEmpty()) 2 else 3
                }
                splitInt.matches(t0) && t1 != null && splitDec.matches(t1) -> {
                    val unit = if (t2 == "元") "元" else ""
                    result.add("$t0$t1$unit")
                    i += if (unit.isEmpty()) 2 else 3
                }
                splitUnitAttachable.matches(t0) && t1 == "元" -> {
                    result.add("${t0.replace('￥', '¥')}元")
                    i += 2
                }
                else -> {
                    result.add(tokens[i])
                    i++
                }
            }
        }
        return result
    }

    internal fun coalesceAmountTokens(rawTokens: List<String>): List<String> =
        coalesceRawAmountTokens(rawTokens).map { it.replace(whitespace, "") }.filter(String::isNotBlank)

    fun eligibleActivity(packageName: String, activity: String): Boolean {
        if (PaymentApps.supported(packageName) && activity == "$packageName.DialogResultWindow") return true
        return when (packageName) {
            PaymentApps.WECHAT -> activity in setOf(WECHAT_FRAMEWORK_RESULT, WECHAT_LITE_RESULT, WECHAT_LITE_OPAQUE_RESULT) ||
                activity.startsWith("com.tencent.mm.plugin.") &&
                listOf(".wallet.", ".wallet_core.", ".remittance.", ".wxpay.", ".webview.ui.tools.").any(activity::contains)
            PaymentApps.ALIPAY -> listOf("com.alipay.", "${PaymentApps.ALIPAY}.", "com.antgroup.", "com.antfin.").any(activity::startsWith)
            // An SDK or e-commerce result may live in host/payment containers; content validation below is stricter.
            PaymentApps.MEITUAN -> listOf("com.sankuai.", "com.meituan.", "com.dianping.", "com.alipay.").any(activity::startsWith)
            PaymentApps.TAOBAO -> listOf("com.taobao.", "com.alibaba.", "com.tmall.", "com.alipay.").any(activity::startsWith)
            PaymentApps.PINDUODUO -> listOf("com.xunmeng.", "com.alipay.").any(activity::startsWith)
            PaymentApps.JD -> listOf("com.jingdong.", "com.jd.", "com.jdpaysdk.", "com.wangyin.", "com.alipay.").any(activity::startsWith)
            PaymentApps.DOUYIN -> listOf("com.ss.android.ugc.aweme.", "com.bytedance.", "com.android.bytedance.", "com.alipay.").any(activity::startsWith)
            else -> false
        }
    }

    fun detect(page: PaymentPage, visitId: String? = null): PaymentMatch? {
        if (CapturePrivacy.sensitive(page) || !eligibleActivity(page.packageName, page.activity)) return null
        // Automatic capture is the immediate payment result, never a historical bill opened
        // by the user. WalletOrderInfoNewUI is reused as WeChat's live merchant result
        // screen when an explicit completion button is present and bill-history links are absent.
        val isLiveWalletOrderInfo = page.packageName == PaymentApps.WECHAT && page.activity == WECHAT_ORDER_INFO_UI
        if (historyActivity.containsMatchIn(page.activity) && !isLiveWalletOrderInfo) return null
        val orderedTexts = coalesceAmountTokens(page.texts)
        val texts = orderedTexts.distinct()
        if (texts.any { it in historicalTexts }) return null
        // Never request pixels to discover whether an unreadable container is a result
        // or a password page. Success evidence is required BEFORE the screenshot API.
        val dedicated = page.packageName == PaymentApps.WECHAT && page.activity in dedicatedWechatResults
        if (texts.isEmpty()) return null
        val joined = texts.joinToString("|")
        if (coreProhibited.any(joined::contains)) return null
        if (texts.any { it.contains("先用后付") && !payLaterPromo.containsMatchIn(it) }) return null
        val completionControl = texts.any {
            it in setOf(
                "完成",
                "返回商家",
                "返回商户",
                "返回应用",
                "完成付款",
                "继续购物",
                "查看订单",
                "返回首页",
                "回到首页",
                "继续逛逛",
                "去逛逛",
                "返回直播间",
                "继续看直播",
                "继续刷视频",
            )
        }
        if (isLiveWalletOrderInfo && (!completionControl || texts.any { it in liveOrderInfoExcludedTerms })) return null
        val hasIncomingTransfer = texts.any { it in incomingTransferTerms }
        val ecommerce = page.packageName in PaymentApps.ecommercePackages
        val standardSuccess = texts.any { value ->
            val status = value.removePrefix("当前状态").removePrefix("交易状态").trimStart(':', '：').trimEnd('!', '！', '。', '.')
            status in successStatuses ||
                (dedicated && receivedStatus.matches(status)) ||
                outgoingTransferStatus.matches(status) ||
                successWithMessage.matches(status)
        }
        val wechatAwaitingTransfer = page.packageName == PaymentApps.WECHAT &&
            page.activity in wechatTransferResultActivities &&
            completionControl &&
            !hasIncomingTransfer &&
            texts.any { value ->
                val status = value.removePrefix("当前状态").removePrefix("交易状态").trimStart(':', '：')
                awaitingRecipientStatus.matches(status)
            }
        val ecommerceOrderSuccess = ecommerce && texts.any { value ->
            val status = value.removePrefix("当前状态").removePrefix("交易状态").trimStart(':', '：').trimEnd('!', '！', '。', '.')
            status in ecommerceOrderSuccessStatuses
        }
        if (!standardSuccess && orderOnlyProhibited.any(joined::contains)) return null
        if (hasIncomingTransfer && !standardSuccess) return null
        if (!standardSuccess && !wechatAwaitingTransfer && !ecommerceOrderSuccess) return null
        val actualAmounts = orderedTexts.flatMapIndexed { index, text ->
            actualAmountLabels.firstOrNull { label ->
                text.startsWith(label) && !(label == "实付" && text.startsWith("实付价"))
            }?.let { label ->
                val own = amounts(text.removePrefix(label).trimStart(':', '：'))
                if (own.isNotEmpty()) own else amounts(orderedTexts.getOrNull(index + 1).orEmpty())
            }.orEmpty()
        }.distinct()
        // SDK result containers are shared by merchants. Their coupon/reward cards
        // are not additional payments; retain every nonpromotional amount so that
        // genuinely ambiguous totals still fail closed instead of choosing one.
        val allAmounts = orderedTexts.filterIndexed { index, text ->
            val ownPromo = promotionLabels.any(text::contains) && actualAmountLabels.none(text::contains)
            val prevPromo = orderedTexts.getOrNull(index - 1)?.let { prev ->
                promotionLabels.any(prev::contains) && actualAmountLabels.none(prev::contains) && amounts(prev).isEmpty()
            } == true
            !ownPromo && !prevPromo
        }.flatMap(::amounts).distinct()
        // An explicit paid total disambiguates original price/discount on a result screen.
        val selectedAmounts = if (actualAmounts.isNotEmpty()) actualAmounts else allAmounts
        if (selectedAmounts.size != 1 || selectedAmounts.single() <= 0) return null
        if (ecommerce && ecommerceOrderSuccess && !standardSuccess && actualAmounts.size != 1) return null
        val transaction = transactionId(orderedTexts)
        val hasTime = listOf("支付时间", "付款时间", "转账时间", "交易时间", "收款时间").any(joined::contains)
        val hasItemPriceOnly = texts.any { it.startsWith("商品价格") || it.startsWith("实付价") }
        val genericWeb = listOf("webview", "webactivity", "h5", "nebula", "browser").any(page.activity.lowercase()::contains)
        if (ecommerce) {
            // Product/order pages are insufficient. Require an explicit paid total, transaction
            // structure, or completed payment screen with completion control and unambiguous total.
            if (actualAmounts.size != 1 && !(transaction != null && hasTime) &&
                !(standardSuccess && completionControl && !hasItemPriceOnly)) return null
        } else if (genericWeb && !(completionControl && actualAmounts.size==1)) return null
        return match(page, texts, transaction, selectedAmounts.single(), visitId)
    }

    private fun amounts(text: String): List<Long> = (if (bareAmount.matches(text)) {
        listOf(text.trimStart('+', '-', '−'))
    } else currencyAmount.findAll(text).map { it.groupValues[1].ifBlank { it.groupValues[2] } }.toList())
        .mapNotNull(Money::parseCents)

    private fun transactionId(texts: List<String>): String? = texts.firstNotNullOfOrNull { text ->
        transactionLabels.firstNotNullOfOrNull { label ->
            if (!text.startsWith(label)) null
            else text.removePrefix(label).trimStart(':', '：').takeIf(idPattern::matches)
        }
    } ?: texts.indices.firstNotNullOfOrNull { index ->
        if (texts[index].trimEnd(':', '：') !in transactionLabels) null
        else texts.getOrNull(index + 1)?.takeIf(idPattern::matches)
    }

    private fun match(page: PaymentPage, texts: List<String>, transaction: String?, amountCents: Long, visitId: String?): PaymentMatch {
        val canonical = if (transaction != null) "${page.packageName}|transaction:$transaction" else {
            val content = texts.filterNot { clockText.matches(it) }.sorted().joinToString("|")
            "${page.packageName}|${page.windowId}|${page.activity}|$content"
        }
        fun hash(value: String) = java.security.MessageDigest.getInstance("SHA-256").digest(value.toByteArray())
            .joinToString("") { "%02x".format(it) }
        // Full content still protects the screenshot boundary. Promotions may refresh
        // inside a retained result window without creating another payment event.
        val signature = hash(canonical)
        val identity = if (transaction != null) signature else
            hash("${page.packageName}|${visitId ?: "${page.windowId}|${page.activity}"}|amount:$amountCents")
        return PaymentMatch(
            signature = signature,
            transactionId = transaction,
            packageName = page.packageName,
            windowId = page.windowId,
            activity = page.activity,
            eventIdentity = identity,
            texts = page.texts.map(String::trim).filter(String::isNotBlank),
            amountCents = amountCents,
        )
    }
}

/** Claim the first valid frame immediately. This gate deduplicates events, not ledger bills. */
class PaymentGate {
    private var current: String? = null
    private val claimed = linkedSetOf<String>()
    @Synchronized fun observe(match: PaymentMatch?): Boolean {
        current = match?.eventIdentity
        return match != null && match.eventIdentity !in claimed
    }
    @Synchronized fun claim(match: PaymentMatch): Boolean {
        if (current != match.eventIdentity || match.eventIdentity in claimed) return false
        claimed += match.eventIdentity
        if (claimed.size > 256) claimed.remove(claimed.first())
        return true
    }
    @Synchronized fun release(match: PaymentMatch) { claimed.remove(match.eventIdentity) }
    @Synchronized fun reset() { current=null;claimed.clear() }
}
