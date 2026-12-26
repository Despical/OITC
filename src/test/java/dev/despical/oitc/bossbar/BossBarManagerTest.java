/*
 * One in the Chamber - A one-shot archery minigame for Minecraft.
 * Copyright (C) 2026  Berke Akçen
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package dev.despical.oitc.bossbar;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * @author Despical
 * <p>
 * Created at 26.12.2026
 */
class BossBarManagerTest {

    @Test
    void handlesZeroCountdownAndOverfilledLobbies() {
        assertEquals(0F, BossBarManager.ratio(0, 0));
        assertEquals(0F, BossBarManager.ratio(-1, 15));
        assertEquals(0.4F, BossBarManager.ratio(10, 25));
        assertEquals(1F, BossBarManager.ratio(6, 2));
    }
}
