package com.pantryflow.application.mapper

import com.pantryflow.application.dto.HouseholdData
import com.pantryflow.application.dto.UserData
import com.pantryflow.domain.model.Household
import com.pantryflow.domain.model.User

fun User.toData() = UserData(id, email.value, displayName.value)

fun Household.toData() = HouseholdData(id, name.value, inviteCode.value)
