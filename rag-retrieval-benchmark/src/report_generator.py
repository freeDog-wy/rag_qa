import os
import json
from typing import Dict, List
import plotly.express as px
import plotly.graph_objects as go
from plotly.subplots import make_subplots
import pandas as pd
from jinja2 import Template
from loguru import logger
from config.settings import settings

class ReportGenerator:
    """可视化报告生成器"""

    def __init__(self):
        self.template = """
<!DOCTYPE html>
<html lang="zh-CN">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>RAG检索方案对比测试报告</title>
    <style>
        body { font-family: Arial, sans-serif; max-width: 1200px; margin: 0 auto; padding: 20px; }
        .header { text-align: center; margin-bottom: 30px; }
        .section { margin-bottom: 40px; }
        .metrics-table { width: 100%; border-collapse: collapse; margin: 20px 0; }
        .metrics-table th, .metrics-table td { border: 1px solid #ddd; padding: 12px; text-align: center; }
        .metrics-table th { background-color: #f2f2f2; }
        .chart { margin: 30px 0; }
        .error-case { background-color: #f9f9f9; padding: 15px; margin: 10px 0; border-radius: 5px; }
        .error-case h4 { margin-top: 0; color: #d32f2f; }
    </style>
</head>
<body>
    <div class="header">
        <h1>RAG检索方案对比测试报告</h1>
        <p>测试时间: {{ test_time }}</p>
        <p>测试用例数: {{ test_case_count }}</p>
    </div>

    <div class="section">
        <h2>1. 测试方案说明</h2>
        <ul>
            <li><strong>方案1：向量检索</strong> - 仅使用语义向量相似度检索</li>
            <li><strong>方案2：混合检索</strong> - 向量检索 + 关键词检索 + RRF融合</li>
            <li><strong>方案3：混合检索+重排序</strong> - 在混合检索基础上增加BGE重排序</li>
        </ul>
        <p>测试指标：召回率@k (k=1,3,5,10)、端到端准确率</p>
    </div>

    <div class="section">
        <h2>2. 召回率对比</h2>
        <table class="metrics-table">
            <tr>
                <th>方案</th>
                <th>Recall@1</th>
                <th>Recall@3</th>
                <th>Recall@5</th>
                <th>Recall@10</th>
            </tr>
            {% for name, metrics in recall_metrics.items() %}
            <tr>
                <td>{{ name }}</td>
                <td>{{ "%.4f" % metrics["1"] }}</td>
                <td>{{ "%.4f" % metrics["3"] }}</td>
                <td>{{ "%.4f" % metrics["5"] }}</td>
                <td>{{ "%.4f" % metrics["10"] }}</td>
            </tr>
            {% endfor %}
        </table>
        <div class="chart">{{ recall_chart }}</div>
    </div>

    {% if accuracy_metrics %}
    <div class="section">
        <h2>3. 端到端准确率对比</h2>
        <table class="metrics-table">
            <tr>
                <th>方案</th>
                <th>准确率</th>
                <th>正确数/总数</th>
            </tr>
            {% for name, acc in accuracy_metrics.items() %}
            <tr>
                <td>{{ name }}</td>
                <td>{{ "%.4f" % acc['score'] }}</td>
                <td>{{ acc['correct'] }}/{{ acc['total'] }}</td>
            </tr>
            {% endfor %}
        </table>
        <div class="chart">{{ accuracy_chart }}</div>
    </div>
    {% endif %}

    <div class="section">
        <h2>4. 综合对比</h2>
        <div class="chart">{{ combined_chart }}</div>
    </div>

    <div class="section">
        <h2>5. 错误案例示例</h2>
        {% for case in error_cases %}
        <div class="error-case">
            <h4>问题: {{ case.query }}</h4>
            <p><strong>标准答案:</strong> {{ case.standard_answer }}</p>
            <p><strong>AI回答:</strong> {{ case.ai_answer }}</p>
        </div>
        {% endfor %}
    </div>
</body>
</html>
        """

    def generate_charts(self, recall_metrics: Dict, accuracy_metrics: Dict) -> tuple:
        """生成各种图表"""
        # 1. 召回率对比柱状图
        recall_data = []
        for retriever, metrics in recall_metrics.items():
            for k, score in metrics.items():
                recall_data.append({
                    "方案": retriever,
                    "指标": f"Recall@{k}",
                    "分数": score
                })

        recall_df = pd.DataFrame(recall_data)
        recall_fig = px.bar(
            recall_df,
            x="指标",
            y="分数",
            color="方案",
            barmode="group",
            title="召回率对比",
            text_auto=".4f"
        )
        recall_fig.update_layout(yaxis_range=[0, 1])
        recall_chart = recall_fig.to_html(full_html=False)

        # 2. 准确率对比柱状图（如果有数据）
        accuracy_chart = ""
        if accuracy_metrics:
            accuracy_data = []
            for retriever, acc in accuracy_metrics.items():
                accuracy_data.append({
                    "方案": retriever,
                    "准确率": acc["score"]
                })

            accuracy_df = pd.DataFrame(accuracy_data)
            accuracy_fig = px.bar(
                accuracy_df,
                x="方案",
                y="准确率",
                color="方案",
                title="端到端准确率对比",
                text_auto=".4f"
            )
            accuracy_fig.update_layout(yaxis_range=[0, 1])
            accuracy_chart = accuracy_fig.to_html(full_html=False)

        # 3. 综合对比雷达图
        combined_fig = go.Figure()
        if accuracy_metrics:
            categories = ["Recall@1", "Recall@3", "Recall@5", "Recall@10", "准确率"]
            for retriever in recall_metrics.keys():
                values = [
                    recall_metrics[retriever]["1"],
                    recall_metrics[retriever]["3"],
                    recall_metrics[retriever]["5"],
                    recall_metrics[retriever]["10"],
                    accuracy_metrics[retriever]["score"]
                ]
                combined_fig.add_trace(go.Scatterpolar(
                    r=values,
                    theta=categories,
                    fill='toself',
                    name=retriever
                ))
        else:
            categories = ["Recall@1", "Recall@3", "Recall@5", "Recall@10"]
            for retriever in recall_metrics.keys():
                values = [
                    recall_metrics[retriever]["1"],
                    recall_metrics[retriever]["3"],
                    recall_metrics[retriever]["5"],
                    recall_metrics[retriever]["10"]
                ]
                combined_fig.add_trace(go.Scatterpolar(
                    r=values,
                    theta=categories,
                    fill='toself',
                    name=retriever
                ))

        combined_fig.update_layout(
            polar=dict(
                radialaxis=dict(
                    visible=True,
                    range=[0, 1]
                )),
            showlegend=True,
            title="综合指标对比雷达图"
        )
        combined_chart = combined_fig.to_html(full_html=False)

        return (recall_chart, accuracy_chart, combined_chart)

    def generate_report(self, test_time: str, test_case_count: int) -> None:
        """生成完整的HTML报告"""
        logger.info("开始生成测试报告")

        # 加载所有指标数据
        recall_metrics = {}
        accuracy_metrics = {}
        all_error_cases = []

        retrievers = ["VectorRetriever", "HybridRetriever", "RerankRetriever"]
        retriever_names = {
            "VectorRetriever": "向量检索",
            "HybridRetriever": "混合检索",
            "RerankRetriever": "混合检索+重排序"
        }

        for retriever in retrievers:
            # 加载召回率数据
            recall_path = os.path.join(settings.METRICS_DIR, f"{retriever}_recall.json")
            if os.path.exists(recall_path):
                with open(recall_path, "r", encoding="utf-8") as f:
                    data = json.load(f)
                    recall_metrics[retriever_names[retriever]] = data["average_recall"]

            # 加载准确率数据
            accuracy_path = os.path.join(settings.METRICS_DIR, f"{retriever}_accuracy.json")
            if os.path.exists(accuracy_path):
                with open(accuracy_path, "r", encoding="utf-8") as f:
                    data = json.load(f)
                    accuracy_metrics[retriever_names[retriever]] = {
                        "score": data["accuracy"],
                        "correct": data["correct_count"],
                        "total": data["total_queries"]
                    }
                    # 收集部分错误案例
                    if len(all_error_cases) < 5:
                        all_error_cases.extend(data["error_cases"][:2])

        # 生成图表
        recall_chart, accuracy_chart, combined_chart = self.generate_charts(recall_metrics, accuracy_metrics)

        # 渲染模板
        template = Template(self.template)
        html_content = template.render(
            test_time=test_time,
            test_case_count=test_case_count,
            recall_metrics=recall_metrics,
            accuracy_metrics=accuracy_metrics,
            recall_chart=recall_chart,
            accuracy_chart=accuracy_chart,
            combined_chart=combined_chart,
            error_cases=all_error_cases[:5]  # 最多显示5个错误案例
        )

        # 保存报告
        report_path = os.path.join(settings.REPORTS_DIR, "retrieval_benchmark_report.html")
        with open(report_path, "w", encoding="utf-8") as f:
            f.write(html_content)

        logger.info(f"测试报告已生成: {report_path}")
        print(f"\n测试报告已生成，请查看: {report_path}")
