// SPDX-License-Identifier: GPL-3.0-or-later
package lab.sumire;

/** Offline prompt composition. No editor or clipboard access. */
public final class PromptTemplates {
    private PromptTemplates(){}
    public static String build(int mode,String task,String context,String constraints){
        if(task==null || task.trim().isEmpty())return "";
        StringBuilder out=new StringBuilder("## 依頼\n").append(task.trim());
        if(context!=null&&!context.trim().isEmpty())out.append("\n\n## 背景\n").append(context.trim());
        if(constraints!=null&&!constraints.trim().isEmpty())out.append("\n\n## 条件\n").append(constraints.trim());
        String format;
        switch(mode){
            case 1: format="既存の仕様を確認し、原因を切り分けてから修正してください。変更点とテスト結果、未確認事項を示してください。";break;
            case 2: format="比較基準を明示し、利点・欠点・不確実性を整理して判断してください。";break;
            case 3: format="意図と事実を維持し、自然で簡潔な文章に改善してください。";break;
            default: format="結論を先に示し、根拠と不明点を分けて説明してください。最新情報が必要な場合は信頼できる資料を確認してください。";
        }
        return out.append("\n\n## 回答方針\n").append(format).toString();
    }
}
