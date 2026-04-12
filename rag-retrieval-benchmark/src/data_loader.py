import os
import json
import random
from typing import List, Dict, Tuple
from datasets import load_dataset
from loguru import logger
from tqdm import tqdm
import jieba
from config.settings import settings
import re
random.seed(settings.RANDOM_SEED)

class MedicalDataLoader:
    """医疗问答数据集加载与处理类"""

    def __init__(self):
        self.dataset_name = "shibing624/medical"
        self.kb_docs = []
        self.test_queries = []

    def load_medical_book_dataset(self) -> Tuple[List[Dict], List[Dict]]:
        """加载并处理medical_book_zh.json数据集"""
        file_path = os.path.join(settings.RAW_DATA_DIR, "medical_book_zh.json")
        if not os.path.exists(file_path):
            raise FileNotFoundError(f"未找到medical_book_zh.json，请放到{settings.RAW_DATA_DIR}目录下")

        logger.info("开始处理medical_book_zh.json数据集...")
        all_docs = []
        doc_id = 0
        full_text = ""  # 合并所有行的完整文本

        # 1. 先读取前500行，合并成完整文本
        with open(file_path, "r", encoding="utf-8") as f:
            for line_num, line in enumerate(tqdm(f, desc="合并文本", total=500)):
                if line_num >= 500:  # 只处理前500行
                    break
                try:
                    data = json.loads(line)
                    text = data.get("text", "").strip()
                    if len(text) < 50:  # 过滤过短的文本
                        continue
                    full_text += text + "\n"  # 拼接文本，加换行保留段落分隔
                except Exception as e:
                    logger.warning(f"读取行失败: {str(e)}")
                    continue

        logger.info(f"文本合并完成，总长度: {len(full_text)} 字符")

        # 2. 对完整文本整体分块
        logger.info("开始文本分块...")
        chunks = self._split_text(full_text)
        logger.info(f"分块完成，共 {len(chunks)} 个文档块")

        # 3. 生成文档列表
        for chunk in chunks:
            # 提取标题：取每个块的前20个字符作为标题
            title = chunk[:20].strip() + "..." if len(chunk) > 20 else chunk
            all_docs.append({
                "id": f"med_doc_{doc_id}",
                "content": chunk,
                "source": "medical_book_zh",
                "title": title,
                "split": "train"
            })
            doc_id += 1

        logger.info(f"知识库文档处理完成，共 {len(all_docs)} 个文档块")

        # 生成测试用例
        logger.info(f"生成 {settings.TEST_CASE_COUNT} 条测试用例...")
        test_queries = []

        # 随机选择文档生成问答对（只生成100条测试用例）
        import random
        random.seed(settings.RANDOM_SEED)
        selected_docs = random.sample(all_docs, min(100, len(all_docs)))

        for idx, doc in enumerate(tqdm(selected_docs, desc="生成测试用例")):
            content = doc["content"]

            # 调用LLM生成问题
            question_prompt = f"""
            基于以下医学文本，生成一个普通用户可能会咨询的问题，要自然口语化。
            只返回问题本身，不要任何其他内容。

            文本：{content}
            """
            question = self._call_llm_simple(question_prompt)
            if not question:
                continue

            # 生成标准答案
            answer_prompt = f"""
            基于以下文本，回答上面的问题，答案要准确简洁。
            只返回答案本身，不要任何其他内容。

            文本：{content}
            问题：{question}
            """
            answer = self._call_llm_simple(answer_prompt)
            if not answer:
                continue

            test_queries.append({
                "query_id": f"query_{idx}",
                "question": question,
                "answer": answer,
                "relevant_content": content,
                "relevant_doc_ids": [doc["id"]]
            })

        logger.info(f"测试用例生成完成，共 {len(test_queries)} 条有效用例")

        # 保存处理后的数据
        with open(settings.KB_DOCS_PATH, "w", encoding="utf-8") as f:
            json.dump(all_docs, f, ensure_ascii=False, indent=2)

        with open(os.path.join(settings.PROCESSED_DATA_DIR, "test_queries.json"), "w", encoding="utf-8") as f:
            json.dump(test_queries, f, ensure_ascii=False, indent=2)

        return all_docs, test_queries

    def _call_llm_simple(self, prompt: str) -> str:
        """简单LLM调用，用于生成测试用例"""
        from src.llm_client import llm_client
        try:
            messages = [{"role": "user", "content": prompt}]
            response = llm_client.chat(messages)
            return response.strip() if response else ""
        except Exception as e:
            logger.warning(f"LLM调用失败: {str(e)}")
            return ""

    def download_dataset(self) -> None:
        """下载shibing624/medical数据集"""
        # 优先检查是否有medical_book_zh.json
        if os.path.exists(os.path.join(settings.RAW_DATA_DIR, "medical_book_zh.json")):
            logger.info("检测到medical_book_zh.json数据集，将优先使用")
            kb_docs, test_queries = self.load_medical_book_dataset()
            self.kb_docs = kb_docs
            self.test_queries = test_queries
            return

        raise Exception("请手动下载shibing624/medical数据集并放到data/raw目录下")

    def process_knowledge_docs(self) -> List[Dict]:
        """处理知识库文档"""
        logger.info("开始处理知识库文档")

        # 从train和validation子集中提取所有文档
        all_docs = []
        doc_id = 0

        for split in ["train", "validation"]:
            if split not in self.dataset:
                continue

            for item in tqdm(self.dataset[split], desc=f"处理{split}集文档"):
                content = item.get("content", "").strip()
                if not content:
                    continue

                # 文档分块
                chunks = self._split_text(content)
                for chunk in chunks:
                    all_docs.append({
                        "id": f"doc_{doc_id}",
                        "content": chunk,
                        "source": item.get("source", ""),
                        "title": item.get("title", ""),
                        "split": split
                    })
                    doc_id += 1

        logger.info(f"知识库文档处理完成，共 {len(all_docs)} 个文档块")

        # 保存处理后的知识库
        with open(settings.KB_DOCS_PATH, "w", encoding="utf-8") as f:
            json.dump(all_docs, f, ensure_ascii=False, indent=2)

        self.kb_docs = all_docs
        return all_docs

    def process_test_queries(self) -> List[Dict]:
        """处理测试问答对"""
        logger.info(f"开始处理测试问答对，筛选 {settings.TEST_CASE_COUNT} 条高质量用例")

        if "test" not in self.dataset:
            logger.warning("测试集不存在，从验证集抽样")
            test_data = self.dataset["validation"]
        else:
            test_data = self.dataset["test"]

        all_queries = []
        for item in tqdm(test_data, desc="处理测试问答对"):
            question = item.get("question", "").strip()
            answer = item.get("answer", "").strip()
            content = item.get("content", "").strip()

            if not question or not answer or not content:
                continue

            # 确保问题有对应的答案文档
            relevant_doc_ids = self._find_relevant_docs(content, self.kb_docs)
            if not relevant_doc_ids:
                continue

            all_queries.append({
                "query_id": f"query_{len(all_queries)}",
                "question": question,
                "answer": answer,
                "relevant_content": content,
                "relevant_doc_ids": relevant_doc_ids
            })

            if len(all_queries) >= settings.TEST_CASE_COUNT:
                break

        # 随机打乱
        random.shuffle(all_queries)

        # 保存测试用例
        test_queries_path = os.path.join(settings.PROCESSED_DATA_DIR, "test_queries.json")
        with open(test_queries_path, "w", encoding="utf-8") as f:
            json.dump(all_queries, f, ensure_ascii=False, indent=2)

        logger.info(f"测试问答对处理完成，共筛选 {len(all_queries)} 条有效用例")
        self.test_queries = all_queries
        return all_queries

    def _split_text(self, text: str) -> List[str]:
        """
        文本分块，与生产系统策略一致：
        1. 先按标点分割成句子
        2. 句子组装成不超过chunk_size的块
        3. 单个句子超过chunk_size则单独作为块
        4. 保留overlap重叠逻辑
        """
        if len(text) <= settings.CHUNK_SIZE:
            return [text]

        # 1. 按标点分割句子（支持中英文句号、逗号、感叹号、问号、分号）
        # 正则匹配分隔符，同时保留分隔符
        sentence_sep_pattern = r'([。！？,，；;.!?])'
        parts = re.split(sentence_sep_pattern, text)
        
        # 把分隔符和前面的内容合并成完整句子
        sentences = []
        current_sentence = ""
        for part in parts:
            if re.match(sentence_sep_pattern, part):
                current_sentence += part
                if current_sentence.strip():
                    sentences.append(current_sentence.strip())
                current_sentence = ""
            else:
                current_sentence += part
        # 处理最后没有标点的剩余内容
        if current_sentence.strip():
            sentences.append(current_sentence.strip())

        # 2. 组装句子成块
        chunks = []
        current_chunk = ""
        current_length = 0

        for sentence in sentences:
            sentence_length = len(sentence)
            
            # 单个句子超过chunk_size，直接作为单独块
            if sentence_length > settings.CHUNK_SIZE:
                if current_chunk:  # 先把当前已组装的块保存
                    chunks.append(current_chunk.strip())
                    current_chunk = ""
                    current_length = 0
                chunks.append(sentence.strip())
                continue
            
            # 加上当前句子不超过chunk_size，就加入当前块
            if current_length + sentence_length <= settings.CHUNK_SIZE:
                current_chunk += sentence
                current_length += sentence_length
            else:
                # 保存当前块
                chunks.append(current_chunk.strip())
                # 新块的重叠部分：取上一个块的最后CHUNK_OVERLAP个字符
                overlap = current_chunk[-settings.CHUNK_OVERLAP:] if len(current_chunk) >= settings.CHUNK_OVERLAP else current_chunk
                current_chunk = overlap + sentence
                current_length = len(current_chunk)

        # 处理最后剩余的块
        if current_chunk.strip():
            chunks.append(current_chunk.strip())

        # 去重空块
        return [chunk for chunk in chunks if chunk]


    def _find_relevant_docs(self, content: str, docs: List[Dict], threshold: float = 0.3) -> List[str]:
        """查找与内容相关的文档ID（基于字符重叠率）"""
        content_words = set(jieba.lcut(content))
        relevant_ids = []

        for doc in docs:
            doc_words = set(jieba.lcut(doc["content"]))
            if len(content_words) == 0 or len(doc_words) == 0:
                continue

            intersection = len(content_words & doc_words)
            union = len(content_words | doc_words)
            jaccard = intersection / union if union > 0 else 0

            if jaccard >= threshold:
                relevant_ids.append(doc["id"])

        return relevant_ids

    def load_processed_data(self) -> Tuple[List[Dict], List[Dict]]:
        """加载已处理的数据（如果存在）"""
        if os.path.exists(settings.KB_DOCS_PATH) and os.path.exists(os.path.join(settings.PROCESSED_DATA_DIR, "test_queries.json")):
            logger.info("加载已处理的数据集")

            with open(settings.KB_DOCS_PATH, "r", encoding="utf-8") as f:
                self.kb_docs = json.load(f)

            with open(os.path.join(settings.PROCESSED_DATA_DIR, "test_queries.json"), "r", encoding="utf-8") as f:
                self.test_queries = json.load(f)

            return self.kb_docs, self.test_queries
        else:
            logger.info("未找到已处理数据，将生成模拟数据集（如需使用真实数据集请手动下载后放到data/raw目录）")
            try:
                self.download_dataset()
                # kb_docs = self.process_knowledge_docs()
                # test_queries = self.process_test_queries()
                return self.kb_docs, self.test_queries
            except Exception as e:
                logger.warning(f"加载真实数据集失败: {str(e)}，将使用模拟数据集")
                return self.generate_mock_data()

if __name__ == "__main__":
    # 测试数据加载
    loader = MedicalDataLoader()
    kb_docs, test_queries = loader.load_processed_data()
    print(f"知识库文档数: {len(kb_docs)}")
    print(f"测试用例数: {len(test_queries)}")
