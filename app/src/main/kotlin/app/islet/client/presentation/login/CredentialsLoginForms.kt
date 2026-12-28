package app.islet.client.ui
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.theme.MiuixTheme
import app.islet.client.core.model.user.GeetestResult
import app.islet.client.feature.login.application.CredentialsLoginUiState
import app.islet.client.presentation.login.GeetestDialog
import app.islet.client.presentation.login.consumeGeetestEvent
import app.islet.client.presentation.login.toLoginGeetestResult

/** 密码 / 短信登录共用的输入行样式与状态提示，两套表单都从这里取件。 */

@Composable
internal fun CredentialsStatusLine(state: CredentialsLoginUiState, retryLabel: String = "重试", onRetry: (() -> Unit)? = null) {
    if (state.status.isNotBlank()) {
        Spacer(Modifier.height(14.dp))
        Text(
            text = state.status,
            color = MiuixTheme.colorScheme.onBackgroundVariant,
            fontSize = 13.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
    if (onRetry != null && !state.loading && state.geetest == null && state.risk == null && state.status.isNotBlank()) {
        Spacer(Modifier.height(14.dp))
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(MiuixTheme.colorScheme.primary)
                .clickable(onClick = onRetry)
                .padding(horizontal = 24.dp, vertical = 10.dp),
        ) {
            Text(text = retryLabel, color = MiuixTheme.colorScheme.onPrimary, fontSize = 14.sp)
        }
    }
}

@Composable
internal fun CredentialsSubmitButton(label: String, enabled: Boolean, onClick: () -> Unit) {
    val colors = MiuixTheme.colorScheme
    Spacer(Modifier.height(18.dp))
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .background(if (enabled) colors.primary else colors.onBackgroundVariant.copy(alpha = 0.3f))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 13.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = if (enabled) label else "请稍候…", color = colors.onPrimary, fontSize = 15.sp)
    }
}

@Composable
internal fun CredentialsTextField(
    hint: String,
    value: String,
    onValueChange: (String) -> Unit,
    password: Boolean = false,
    number: Boolean = false,
) {
    top.yukonga.miuix.kmp.basic.TextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth(),
        label = hint,
        keyboardOptions = KeyboardOptions(
            keyboardType = when {
                password -> KeyboardType.Password
                number -> KeyboardType.Number
                else -> KeyboardType.Text
            },
        ),
        visualTransformation = if (password) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
    )
}

/**
 * 极验流程统一编排：state.geetest 出现时弹 WebView，结果经 consumeGeetestEvent
 * 回传后调用 onVerified（由各表单决定是重试登录还是重发短信）。
 */
@Composable
internal fun GeetestFlow(state: CredentialsLoginUiState, onVerified: (GeetestResult) -> Unit) {
    val session = state.geetest ?: return
    var showDialog by remember(session) { mutableStateOf(true) }
    val currentOnVerified by androidx.compose.runtime.rememberUpdatedState(onVerified)
    if (!showDialog) return
    GeetestDialog(
        gt = session.geeGt,
        challenge = session.geeChallenge,
        isV4 = session.recaptchaType == "geetest4",
        onError = { showDialog = false },
        onDismiss = { showDialog = false },
    )
    // bridge 回调在 WebView 线程暂存，这里轮询消费。
    LaunchedEffect(session) {
        while (showDialog) {
            kotlinx.coroutines.delay(200)
            val event = consumeGeetestEvent() ?: continue
            when (event.type) {
                "success" -> {
                    val response = event.response ?: continue
                    showDialog = false
                    currentOnVerified(response.toLoginGeetestResult(session))
                    break
                }
                else -> {
                    showDialog = false
                    break
                }
            }
        }
    }
}

@Composable
internal fun PasswordLoginForm(controller: app.islet.client.feature.login.application.PasswordLoginStateHolder) {
    val colors = MiuixTheme.colorScheme
    val state by controller.state.collectAsState()
    val scope = rememberCoroutineScope()
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var riskCode by remember { mutableStateOf("") }

    GeetestFlow(state) { geetest ->
        scope.launch {
            // 风控短信的极验要回到「重发短信」，不能拿它去重试密码登录。
            if (controller.state.value.geetestForRiskSms) {
                controller.sendRiskSms(geetest)
            } else {
                controller.login(username, password, geetest)
            }
        }
    }

    val risk = state.risk
    if (risk != null) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("验证绑定手机号：${risk.hideTel ?: "未知"}", fontSize = 15.sp, color = colors.onBackground)
            Spacer(Modifier.height(12.dp))
            CredentialsTextField("短信验证码", riskCode, { riskCode = it }, number = true)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("发送验证码", fontSize = 14.sp, color = colors.primary,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(enabled = !state.loading) { scope.launch { controller.sendRiskSms() } }
                        .padding(horizontal = 16.dp, vertical = 8.dp))
            }
            CredentialsSubmitButton("确认验证", enabled = !state.loading && riskCode.isNotBlank()) {
                scope.launch { controller.verifyRiskPhone(riskCode) }
            }
            CredentialsStatusLine(state)
        }
    } else {
        Column {
            CredentialsTextField("用户名 / 手机号 / 邮箱", username, { username = it })
            Spacer(Modifier.height(12.dp))
            CredentialsTextField("密码", password, { password = it }, password = true)
            CredentialsSubmitButton("登录", enabled = !state.loading && username.isNotBlank() && password.isNotBlank()) {
                scope.launch { controller.login(username, password) }
            }
            CredentialsStatusLine(state)
        }
    }
}

@Composable
internal fun SmsLoginForm(controller: app.islet.client.feature.login.application.SmsLoginStateHolder) {
    val colors = MiuixTheme.colorScheme
    val state by controller.state.collectAsState()
    val scope = rememberCoroutineScope()
    var tel by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var cooldown by remember { mutableStateOf(0) }

    // 每秒刷新倒计时显示。
    LaunchedEffect(Unit) {
        while (true) {
            cooldown = controller.cooldownSeconds()
            kotlinx.coroutines.delay(1000)
        }
    }

    GeetestFlow(state) { geetest ->
        scope.launch {
            controller.send(86, tel, geetest)
        }
    }

    Column {
        CredentialsTextField("手机号", tel, { tel = it }, number = true)
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            top.yukonga.miuix.kmp.basic.TextField(
                value = code,
                onValueChange = { code = it },
                modifier = Modifier.weight(1f),
                label = "验证码",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
            Text(
                text = if (cooldown > 0) "${cooldown}s" else "获取验证码",
                fontSize = 14.sp,
                color = if (cooldown > 0 || state.loading) colors.onBackgroundVariant else colors.primary,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(enabled = cooldown == 0 && !state.loading && tel.isNotBlank()) {
                        scope.launch { controller.send(86, tel) }
                    }
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
        CredentialsSubmitButton("登录", enabled = !state.loading && code.isNotBlank()) {
            scope.launch { controller.login(86, tel, code) }
        }
        CredentialsStatusLine(state)
    }
}
