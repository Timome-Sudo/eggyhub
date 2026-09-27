package com.timome.eggyhub.ui.screen

import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.timome.eggyhub.data.ApiService

@Composable
fun TaskPageContent(
    accessToken: String,
    isGuestMode: Boolean,
    unlockAllTasks: Boolean = false,
    onUnlockReset: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    var tasks by remember { mutableStateOf<List<ApiService.TaskItem>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var isRefreshing by remember { mutableStateOf(false) }
    var coins by remember { mutableIntStateOf(0) }
    var eggBlocks by remember { mutableIntStateOf(0) }
    // 正在领取中的任务ID集合
    val claimingTaskIds = remember { mutableStateListOf<Int>() }

    fun loadData() {
        isLoading = true
        ApiService.fetchTasks(
            accessToken = accessToken,
            onSuccess = { response ->
                Handler(Looper.getMainLooper()).post {
                    tasks = response.tasks
                    isLoading = false
                }
            },
            onFailure = { error ->
                Handler(Looper.getMainLooper()).post {
                    isLoading = false
                    Toast.makeText(context, error, Toast.LENGTH_SHORT).show()
                }
            }
        )
        ApiService.fetchCoins(
            accessToken = accessToken,
            onSuccess = { c ->
                Handler(Looper.getMainLooper()).post { coins = c }
            },
            onFailure = {}
        )
        ApiService.fetchEggCodeBlocks(
            accessToken = accessToken,
            onSuccess = { b ->
                Handler(Looper.getMainLooper()).post { eggBlocks = b }
            },
            onFailure = {}
        )
    }

    fun refreshData() {
        // 下拉刷新时重置解锁状态
        onUnlockReset()
        isRefreshing = true
        ApiService.fetchTasks(
            accessToken = accessToken,
            onSuccess = { response ->
                Handler(Looper.getMainLooper()).post {
                    tasks = response.tasks
                    isRefreshing = false
                }
            },
            onFailure = { error ->
                Handler(Looper.getMainLooper()).post {
                    isRefreshing = false
                    Toast.makeText(context, error, Toast.LENGTH_SHORT).show()
                }
            }
        )
        ApiService.fetchCoins(
            accessToken = accessToken,
            onSuccess = { c ->
                Handler(Looper.getMainLooper()).post { coins = c }
            },
            onFailure = {}
        )
        ApiService.fetchEggCodeBlocks(
            accessToken = accessToken,
            onSuccess = { b ->
                Handler(Looper.getMainLooper()).post { eggBlocks = b }
            },
            onFailure = {}
        )
    }

    LaunchedEffect(accessToken) {
        loadData()
    }

    // 开发者模式：解锁全部任务时，将所有任务设为可领取
    LaunchedEffect(unlockAllTasks) {
        if (unlockAllTasks && tasks.isNotEmpty()) {
            tasks = tasks.map { it.copy(canClaim = true) }
        }
    }

    fun claimTask(task: ApiService.TaskItem) {
        if (claimingTaskIds.contains(task.taskId)) return

        // 开发者模式：解锁全部任务时，不向服务器发送请求，只更新本地状态
        if (unlockAllTasks) {
            claimingTaskIds.add(task.taskId)
            Handler(Looper.getMainLooper()).postDelayed({
                claimingTaskIds.remove(task.taskId)
                tasks = tasks.map { t ->
                    if (t.taskId == task.taskId) {
                        t.copy(
                            claimed = t.claimed + 1,
                            canClaim = false
                        )
                    } else t
                }
                Toast.makeText(context, "（开发者模式）已标记完成", Toast.LENGTH_SHORT).show()
            }, 300)
            return
        }

        claimingTaskIds.add(task.taskId)
        ApiService.claimTask(
            accessToken = accessToken,
            taskId = task.taskId,
            onSuccess = {
                Handler(Looper.getMainLooper()).post {
                    claimingTaskIds.remove(task.taskId)
                    Toast.makeText(context, "领取成功", Toast.LENGTH_SHORT).show()
                    // 更新本地状态：领取后 claimed+1，canClaim 变为 false
                    tasks = tasks.map { t ->
                        if (t.taskId == task.taskId) {
                            t.copy(
                                claimed = t.claimed + 1,
                                canClaim = false
                            )
                        } else t
                    }
                    // 刷新蛋码碎片数量
                    ApiService.fetchCoins(
                        accessToken = accessToken,
                        onSuccess = { c ->
                            Handler(Looper.getMainLooper()).post { coins = c }
                        },
                        onFailure = {}
                    )
                }
            },
            onFailure = { error ->
                Handler(Looper.getMainLooper()).post {
                    claimingTaskIds.remove(task.taskId)
                    Toast.makeText(context, error, Toast.LENGTH_SHORT).show()
                }
            }
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        // 顶部标题栏
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 16.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "任务",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // 蛋码碎片
                AssistChip(
                    onClick = {},
                    label = {
                        Text(
                            text = coins.toString(),
                            fontWeight = FontWeight.SemiBold
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Casino,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    },
                    shape = RoundedCornerShape(50),
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                )

                // 蛋码块
                AssistChip(
                    onClick = {},
                    label = {
                        Text(
                            text = eggBlocks.toString(),
                            fontWeight = FontWeight.SemiBold
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Extension,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.tertiary
                        )
                    },
                    shape = RoundedCornerShape(50),
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                )
            }
        }

        if (isLoading) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
            return@Column
        }

        // 任务列表（支持下拉刷新）
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = { refreshData() },
            modifier = Modifier.fillMaxSize()
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 16.dp)
            ) {
                items(tasks) { task ->
                    TaskCard(
                        task = task,
                        isClaiming = claimingTaskIds.contains(task.taskId),
                        onClaimClick = { claimTask(task) }
                    )
                }
            }
        }
    }
}

@Composable
private fun TaskCard(
    task: ApiService.TaskItem,
    isClaiming: Boolean,
    onClaimClick: () -> Unit
) {
    // 按钮状态动态计算：根据任务数据决定按钮文本和是否启用
    val isFullyCompleted = task.completed >= task.maxTimes && task.claimed >= task.completed
    val buttonText = when {
        isClaiming -> "领取中"
        task.canClaim -> "完成"
        isFullyCompleted -> "已完成"
        else -> "未完成"
    }
    val isButtonEnabled = task.canClaim && !isClaiming

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            // 第一行：任务名称 + 奖励徽章
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = task.name,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )

                // 奖励徽章
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Casino,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = task.reward.toString(),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // 任务描述
            Text(
                text = task.description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(12.dp))

            // 第二行：刷新周期 + 完成次数 + 按钮
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "刷新周期: ${task.refresh} ｜ 完成次数: ${task.completed}/${task.maxTimes}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )

                Spacer(modifier = Modifier.width(12.dp))

                // 按钮：文本和启用状态由任务数据动态决定
                Button(
                    onClick = { if (isButtonEnabled) onClaimClick() },
                    enabled = isButtonEnabled,
                    modifier = Modifier.height(40.dp),
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                        disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                ) {
                    if (isClaiming) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(
                        text = buttonText,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}
