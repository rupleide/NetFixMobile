package com.rupleide.netfix.core.dpibypass

import android.content.Context
import com.rupleide.netfix.core.dpibypass.StrategyTestManager.AddCustomStrategyResult

object StrategyEdit {
    fun save(context: Context, old: String, command: String, name: String): AddCustomStrategyResult {
        val result = StrategyTestManager.addCustomStrategy(context, command, name, StrategyTestManager.strategyNotes[old])
        if (result !is AddCustomStrategyResult.Added) return result
        val oldKey = StrategyTester.normalizeStrategy(old)
        val replacesOwn = StrategyTestManager.isCustomStrategy(old) && StrategyTester.normalizeStrategy(result.command) != oldKey
        if (!replacesOwn) return result
        if (StrategyTestManager.pinnedStrategies.containsKey(old) && !StrategyTestManager.pinnedStrategies.containsKey(result.command)) {
            StrategyTestManager.togglePin(context, result.command)
        }
        NetworkKind.values()
            .filter { kind -> StrategyTestManager.selectedStrategyFor(context, kind)?.let(StrategyTester::normalizeStrategy) == oldKey }
            .forEach { kind -> StrategyTestManager.chooseConfigFor(context, kind, result.command) }
        StrategyTestManager.deleteStrategy(context, old)
        return result
    }
}
