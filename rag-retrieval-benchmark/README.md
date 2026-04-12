# RAG检索方案对比测试工具

本项目用于对比三种检索方案在医疗问答数据集上的表现：
1. 单一向量检索
2. 混合检索（向量+关键词RRF融合）
3. 混合检索+重排序

## 环境要求
- Python 3.10+
- Elasticsearch 8.x+ (需要支持dense_vector类型和KNN查询)

## 快速开始

### 1. 安装依赖
```bash
pip install -r requirements.txt
```

### 2. 配置环境变量
```bash
cp .env.example .env
# 编辑.env文件，填写你的API密钥和ES连接信息
```

### 3. 运行测试
```bash
python run_benchmark.py
```

## 项目结构
```
├── config/              # 配置文件
├── data/                # 数据目录
│   ├── raw/            # 原始数据集
│   └── processed/      # 处理后的数据集
├── src/
│   ├── retrieval/      # 检索器实现
│   ├── evaluation/     # 评估模块
│   ├── data_loader.py  # 数据集加载
│   ├── knowledge_base.py  # 知识库构建
│   ├── llm_client.py   # LLM客户端
│   └── report_generator.py  # 报告生成
├── results/            # 测试结果
│   ├── metrics/        # 指标数据
│   └── reports/        # 可视化报告
└── run_benchmark.py    # 主执行脚本
```

## 测试指标
- **召回率@k**：前k个检索结果中包含正确答案的比例
- **端到端准确率**：LLM基于检索结果生成的回答与标准答案的一致性

## 输出结果
测试完成后会在`results/reports/`目录下生成可视化HTML报告，包含：
1. 三种方案的召回率对比图表
2. 三种方案的准确率对比图表
3. 错误案例分析
4. 详细的指标统计
