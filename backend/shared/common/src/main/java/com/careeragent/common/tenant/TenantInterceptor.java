package com.careeragent.common.tenant;

import com.careeragent.common.entity.BaseEntity;
import org.hibernate.CallbackException;
import org.hibernate.Interceptor;
import org.hibernate.type.Type;

public class TenantInterceptor implements Interceptor {

    @Override
    public boolean onSave(Object entity, Object id, Object[] state, String[] propertyNames, Type[] types) 
            throws CallbackException {
        if (entity instanceof BaseEntity baseEntity) {
            if (baseEntity.getTenantId() == null) {
                baseEntity.setTenantId(TenantContext.getCurrentTenant());
            }
        }
        return false;
    }
}
