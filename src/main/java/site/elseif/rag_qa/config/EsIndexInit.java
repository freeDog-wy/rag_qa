package site.elseif.rag_qa.config;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import site.elseif.rag_qa.modules.retrieval.service.ElasticsearchService;

/**
 * ES索引初始化
 */
@Component
@RequiredArgsConstructor
public class EsIndexInit implements ApplicationRunner {

    private final ElasticsearchService elasticsearchService;

    @Override
    public void run(ApplicationArguments args) throws Exception {
        // 初始化ES索引
        elasticsearchService.initIndex();
    }
}