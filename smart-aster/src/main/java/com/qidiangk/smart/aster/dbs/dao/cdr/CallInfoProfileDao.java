package com.qidiangk.smart.aster.dbs.dao.cdr;

import com.qidiangk.smart.aster.dbs.dao.cdr.mapper.CallInfoProfileMapper;
import com.qidiangk.smart.aster.dbs.entity.cdr.CallInfoProfileDO;
import org.springframework.stereotype.Repository;
import top.jpower.core.dbs.dbs.dao.JpowerServiceImpl;

/**
 * 用户画像 Dao
 *
 * @author mr.g
 */
@Repository
public class CallInfoProfileDao extends JpowerServiceImpl<CallInfoProfileMapper, CallInfoProfileDO> {
}
