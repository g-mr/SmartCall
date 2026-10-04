package com.qidiangk.smart.aster.voice;

import com.qidiangk.smart.aster.dbs.entity.model.ModelDO;
import top.jpower.core.exception.enums.JpowerError;
import top.jpower.core.exception.throwable.JpowerException;

import java.util.Collections;
import java.util.Set;

/**
 * 音色注册客户端（厂商中立 SPI）
 * <br/>
 * 专注音色注册能力（声音复刻 / 声音设计），与实时流会话适配器（RealtimeModelAdapter）无关。
 * 每个厂商提供一个实现（注册为 Spring Bean 即自动发现），由 {@link VoiceClientFactory} 按 provider 路由。
 * 厂商不支持的创建方式由对应方法直接抛出业务异常。新增厂商只需新增实现，无需改动 Service 与工厂。
 *
 * @author mr.g
 */
public interface VoiceClient {

    /**
     * 厂商标识（对应 {@link ModelDO#getProvider()}，字典 MODEL_PROVIDER，不区分大小写）
     */
    String provider();

    /**
     * 声音复刻：以示例音频外链注册音色，返回厂商分配的音色标识。
     *
     * @param modelDO  模型（提供 model/apiKey/url）
     * @param audioUrl 示例音频外链（公网可访问、无需鉴权）
     * @return 音色标识（voiceId）
     */
    default String cloningVoice(ModelDO modelDO, String audioUrl) {
        throw new JpowerException(JpowerError.Business.getCode(), "当前模型不支持音色克隆创建方式");
    }

    /**
     * 声音设计：以文本描述生成音色，返回厂商分配的音色标识。
     * <br/>
     * 默认不支持，支持的厂商覆写本方法。
     *
     * @param modelDO 模型（提供 model/apiKey/url）
     * @param prompt  音色描述文本
     * @return 音色标识（voiceId）
     */
    default String designVoice(ModelDO modelDO, String prompt) {
        throw new JpowerException(JpowerError.Business.getCode(), "当前模型不支持音色设计创建方式");
    }

    /**
     * 删除云端注册的音色。
     * <br/>
     * 默认不支持，支持的厂商覆写本方法。
     *
     * @param modelDO 模型（提供 model/apiKey/url）
     * @param voiceId 厂商音色标识
     */
    default void deleteVoice(ModelDO modelDO, String voiceId) {
        throw new JpowerException(JpowerError.Business.getCode(), "当前模型不支持音色删除");
    }

    /**
     * 声明本厂商针对指定模型支持的音色创建方式（{@link com.qidiangk.smart.aster.constants.VoiceCreateTypeEnum} 的 type 值）。
     * <br/>
     * 仅含依赖厂商能力的创建方式（声音复刻 / 声音设计）；与厂商无关的内置音色由 Service 统一补充。
     * 默认不支持任何厂商侧创建方式，支持的厂商覆写本方法声明。
     *
     * @param model 模型名称（{@link ModelDO#getModel()}），用于按不同模型系列/版本差异化返回
     * @return 支持的创建类型集合
     */
    default Set<Integer> supportedCreateTypes(String model) {
        return Collections.emptySet();
    }
}
