package com.qidiangk.smart.maxkb.client;

import com.github.lianjiatech.retrofit.spring.boot.core.RetrofitClient;
import com.qidiangk.smart.maxkb.client.po.knowledge.HitTestBO;
import com.qidiangk.smart.maxkb.client.po.knowledge.KbParagraphDO;
import com.qidiangk.smart.maxkb.config.annotation.Return;
import com.qidiangk.smart.maxkb.config.annotation.Token;
import com.qidiangk.smart.maxkb.pojo.vo.SelectVO;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.POST;
import retrofit2.http.Path;
import retrofit2.http.Query;

import java.util.List;

/**
 * 知识库命中测试(hit_test)客户端：admin/api 路径 + @Token 注入 Bearer login-token + @Return 解包 {code,message,data}。
 * <br/>
 * readTimeoutMs 按实时性收紧（勿沿用 chat 客户端的 readTimeoutMs=0 无限等待），保证端到端在业务侧超时窗口内返回。
 *
 * @author mr.g
 */
@RetrofitClient(baseUrl = "${maxkb.baseUrl}", path = "admin/api", readTimeoutMs = 1000)
@Token
public interface KnowledgeApiClient {

    /**
     * 知识库命中测试：只检索不生成，返回命中段落（按 similarity 降序）。
     * <br/>
     * @Return 自动解包 {code,message,data} 取 data；code≠200 抛 JpowerException(509)。
     *
     * @param workspaceId 工作空间ID（path workspace_id）
     * @param knowledgeId 知识库ID（path knowledge_id）
     * @param body        检索请求体
     * @return 命中段落列表
     */
    @POST("workspace/{workspaceId}/knowledge/{knowledgeId}/hit_test")
    @Return
    List<KbParagraphDO> hitTest(@Path("workspaceId") String workspaceId,
                                @Path("knowledgeId") String knowledgeId,
                                @Body HitTestBO body);

    /**
     * 知识库下拉列表：GET workspace/default/knowledge?folder_id=xxx（仅元数据查询，无向量检索，耗时远低于 hitTest）。
     * <br/>
     * @Return 自动解包 {code,message,data} 取 data（数组）→ List<SelectVO>(id,name)；code≠200 抛 JpowerException(509)。
     *
     * @param folderId 文件夹ID（根目录传 default）
     * @return 知识库下拉项（id=knowledgeId，name=知识库名）
     */
    @GET("workspace/default/knowledge")
    @Return
    List<SelectVO> select(@Query("folder_id") String folderId);
}
