package com.pantryflow.adapters.out.jpa.mapper

import com.pantryflow.adapters.out.jpa.entity.HouseholdJpaEntity
import com.pantryflow.adapters.out.jpa.entity.MembershipJpaEntity
import com.pantryflow.adapters.out.jpa.entity.MembershipJpaId
import com.pantryflow.adapters.out.jpa.entity.UserJpaEntity
import com.pantryflow.domain.model.Household
import com.pantryflow.domain.model.Membership
import com.pantryflow.domain.model.User
import com.pantryflow.domain.valueobject.DisplayName
import com.pantryflow.domain.valueobject.Email
import com.pantryflow.domain.valueobject.HouseholdName
import com.pantryflow.domain.valueobject.InviteCode

fun UserJpaEntity.toDomain() = User(id, Email.of(email), DisplayName.of(displayName))

fun User.toJpa() = UserJpaEntity(id, email.value, displayName.value)

fun HouseholdJpaEntity.toDomain() = Household(id, HouseholdName.of(name), InviteCode.of(inviteCode))

fun Household.toJpa() = HouseholdJpaEntity(id, name.value, inviteCode.value)

fun Membership.toJpa() = MembershipJpaEntity(MembershipJpaId(householdId, userId), role.name)
